package com.gymmaster.mobile;

import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Locale;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import com.gymmaster.common.CurrentUserResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.gymmaster.common.BackMsg;
import com.gymmaster.entity.Customer;
import com.gymmaster.entity.Account;
import com.gymmaster.service.AccountService;
import java.math.BigDecimal;
import com.gymmaster.entity.Goal;
import com.gymmaster.service.CustomerService;
import com.gymmaster.service.GoalService;
import com.gymmaster.utils.RedisCache;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/mobile/v1/auth")
@RequiredArgsConstructor
public class MobileAuthController {
    private final MobileVerificationService verification;
    private final CustomerService customers;
    private final GoalService goals;
    private final AccountService accounts;
    private final PasswordEncoder passwords;
    private final RedisCache redis;
    private final CurrentUserResolver currentUser;
    private final JdbcTemplate jdbc;

    public record CodeRequest(@NotBlank @Pattern(regexp = "REGISTER|RESET") String purpose,
            @NotBlank @Size(min = 3, max = 20) String username, @NotBlank @Email @Size(max = 100) String email) {}
    public record Registration(@NotBlank @Size(min = 3, max = 20) String username,
            @NotBlank @Email @Size(max = 100) String email, @NotBlank @Size(max = 20) String firstName,
            @NotBlank @Size(max = 20) String lastName, @NotBlank String password,
            @NotBlank @Pattern(regexp = "[0-9]{8}") String code) {}
    public record Reset(@NotBlank @Size(min = 3, max = 20) String username,
            @NotBlank @Email @Size(max = 100) String email, @NotBlank String password,
            @NotBlank @Pattern(regexp = "[0-9]{8}") String code) {}

    private static String email(String value) { return value.trim().toLowerCase(Locale.ROOT); }
    private static boolean validPassword(String value) {
        int bytes = value.getBytes(StandardCharsets.UTF_8).length;
        return value.length() >= 8 && bytes <= 72;
    }

    public record DeletionRequest(@NotBlank String password) {}

    @PostMapping("/deletion-request")
    @Transactional
    public BackMsg<String> requestDeletion(@Valid @RequestBody DeletionRequest body, HttpServletRequest request) {
        int uid = currentUser.getUserId(request);
        if (!verification.allowPasswordAttempt("delete:" + uid, request.getRemoteAddr()))
            return BackMsg.error("Password could not be verified.");
        Customer customer = customers.getById(uid);
        if (customer == null || !passwords.matches(body.password(), customer.getPassword())) {
            return BackMsg.error("Password could not be verified.");
        }
        jdbc.update("INSERT INTO mobile_account_deletion_request (uid,status) VALUES (?, 'pending') " +
                "ON DUPLICATE KEY UPDATE uid=uid", uid);
        redis.deleteObject("login" + uid);
        redis.deleteObject("session:" + uid);
        return BackMsg.success("Account deletion request received.");
    }

    @PostMapping("/code")
    public BackMsg<String> code(@Valid @RequestBody CodeRequest body, HttpServletRequest request) {
        String username = body.username().trim();
        String email = email(body.email());
        Customer byName = customers.getOne(new LambdaQueryWrapper<Customer>().eq(Customer::getUsername, username), false);
        Customer byEmail = customers.getOne(new LambdaQueryWrapper<Customer>().eq(Customer::getEmail, email), false);
        boolean eligible = "REGISTER".equals(body.purpose()) ? byName == null && byEmail == null
                : byName != null && byEmail != null && byName.getUid().equals(byEmail.getUid());
        verification.request(body.purpose(), username, email, request.getRemoteAddr(), eligible);
        return BackMsg.success("If eligible, a verification code has been sent.");
    }

    @PostMapping("/register")
    @Transactional
    public BackMsg<String> register(@Valid @RequestBody Registration body) {
        String username = body.username().trim();
        String email = email(body.email());
        if (!validPassword(body.password())) return BackMsg.error("Password must be at least 8 characters and at most 72 UTF-8 bytes.");
        if (!verification.consume("REGISTER", username, email, body.code())) return BackMsg.error("Invalid or expired code.");
        if (customers.count(new LambdaQueryWrapper<Customer>().eq(Customer::getUsername, username)
                .or().eq(Customer::getEmail, email)) > 0) return BackMsg.error("Account already exists.");
        Customer customer = new Customer();
        customer.setUsername(username);
        customer.setEmail(email);
        customer.setFirstName(body.firstName().trim());
        customer.setLastName(body.lastName().trim());
        customer.setPassword(passwords.encode(body.password()));
        customer.setProfile("default.png");
        customer.setJoindate(Date.valueOf(LocalDate.now()));
        customer.setMembership("free trail");
        customers.save(customer);
        Goal goal = new Goal();
        goal.setUid(customer.getUid());
        goal.setTarget("System initial");
        goals.save(goal);
        Account wallet = new Account();
        wallet.setUid(customer.getUid());
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setMethod("Wallet");
        wallet.setActive(true);
        accounts.save(wallet);
        return BackMsg.success("Registration successful.");
    }

    @PostMapping("/reset")
    @Transactional
    public BackMsg<String> reset(@Valid @RequestBody Reset body) {
        String username = body.username().trim();
        String email = email(body.email());
        if (!validPassword(body.password())) return BackMsg.error("Password must be at least 8 characters and at most 72 UTF-8 bytes.");
        if (!verification.consume("RESET", username, email, body.code())) return BackMsg.error("Invalid or expired code.");
        Customer customer = customers.getOne(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getUsername, username).eq(Customer::getEmail, email), false);
        if (customer == null) return BackMsg.error("Invalid or expired code.");
        customers.update(new LambdaUpdateWrapper<Customer>().eq(Customer::getUid, customer.getUid())
                .set(Customer::getPassword, passwords.encode(body.password())));
        redis.deleteObject("login" + customer.getUid());
        redis.deleteObject("session:" + customer.getUid());
        return BackMsg.success("Password has been reset.");
    }
}
