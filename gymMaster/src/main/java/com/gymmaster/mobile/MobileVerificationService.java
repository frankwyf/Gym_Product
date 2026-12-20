package com.gymmaster.mobile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MobileVerificationService {
    private static final Logger log = LoggerFactory.getLogger(MobileVerificationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<Long> RATE = new DefaultRedisScript<>(
            "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],3600) end; return n", Long.class);
    private static final DefaultRedisScript<Long> ATTEMPT = new DefaultRedisScript<>(
            "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],300) end; return n", Long.class);
    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>(
            "local v=redis.call('GET',KEYS[1]); if not v then return 0 end; " +
            "local n=redis.call('INCR',KEYS[2]); if n==1 then redis.call('EXPIRE',KEYS[2],600) end; " +
            "if n>5 then redis.call('DEL',KEYS[1]); return 0 end; " +
            "if v~=ARGV[1] then return 0 end; redis.call('DEL',KEYS[1],KEYS[2]); return 1", Long.class);

    private final StringRedisTemplate redis;
    private final JavaMailSender mail;
    private final String sender;

    public MobileVerificationService(StringRedisTemplate redis, JavaMailSender mail,
            @Value("${spring.mail.username}") String sender) {
        this.redis = redis;
        this.mail = mail;
        this.sender = sender;
    }

    private static String digest(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String key(String purpose, String username, String email) {
        return "mobile:verify:{" + digest(purpose + "\n" + username + "\n" + email) + "}";
    }

    public void request(String purpose, String username, String email, String ip, boolean eligible) {
        Long count = redis.execute(RATE, List.of("mobile:rate:" + digest(ip)));
        if (count == null || count > 10) return;
        String key = key(purpose, username, email);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key + ":cooldown", "1", Duration.ofSeconds(60)))) return;
        if (!eligible) return;
        String code = String.format(java.util.Locale.ROOT, "%08d", RANDOM.nextInt(100000000));
        redis.delete(key + ":attempts");
        redis.opsForValue().set(key + ":code", digest(code), Duration.ofMinutes(10));
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(sender);
            message.setTo(email);
            message.setSubject("Gym Product verification code");
            message.setText("Your " + purpose.toLowerCase(java.util.Locale.ROOT) + " code is " + code + ". It expires in 10 minutes.");
            mail.send(message);
        } catch (RuntimeException e) {
            redis.delete(key + ":code");
            log.warn("Mobile verification email could not be sent");
        }
    }

    public boolean allowPasswordAttempt(String scope, String ip) {
        Long address = redis.execute(ATTEMPT, List.of("mobile:password:ip:" + digest(ip)));
        Long identity = redis.execute(ATTEMPT, List.of("mobile:password:identity:" + digest(scope)));
        return address != null && address <= 60 && identity != null && identity <= 10;
    }

    public boolean consume(String purpose, String username, String email, String code) {
        if (code == null || !code.matches("[0-9]{8}")) return false;
        String key = key(purpose, username, email);
        Long result = redis.execute(CONSUME, List.of(key + ":code", key + ":attempts"), digest(code));
        return Long.valueOf(1).equals(result);
    }
}
