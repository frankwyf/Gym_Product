package com.gymmaster.mobile;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.*;
import com.gymmaster.common.BackMsg;
import com.gymmaster.common.CurrentUserResolver;
import com.gymmaster.entity.Posts;
import com.gymmaster.exception.BusinessException;
import com.gymmaster.service.PostsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/mobile/v1/community")
@RequiredArgsConstructor
public class MobileCommunityController {
    private final CurrentUserResolver currentUser;
    private final JdbcTemplate jdbc;
    private final PostsService posts;
    private final StringRedisTemplate redis;

    public record Entry(int id, String content, String status, boolean mine) {}
    public record Create(@NotBlank @Size(max = 255) String content) {}
    public record Report(@NotBlank @Pattern(regexp = "abuse|spam|other") String reason) {}

    @GetMapping
    public BackMsg<List<Entry>> feed(HttpServletRequest request) {
        int uid = currentUser.getUserId(request);
        var entries = jdbc.query("SELECT p.pid,p.content,r.status,p.author FROM posts p " +
                "JOIN mobile_post_review r ON r.pid=p.pid " +
                "LEFT JOIN mobile_blocked_author b ON b.uid=? AND b.author=p.author " +
                "LEFT JOIN mobile_content_report c ON c.uid=? AND c.pid=p.pid " +
                "WHERE b.author IS NULL AND c.pid IS NULL AND (r.status='approved' OR (p.author=? AND r.status='pending')) " +
                "ORDER BY p.pid DESC LIMIT 50",
                (rs, n) -> new Entry(rs.getInt("pid"), rs.getString("content"), rs.getString("status"),
                        rs.getInt("author") == uid), uid, uid, uid);
        return BackMsg.success(entries);
    }

    @PostMapping
    @Transactional
    public BackMsg<Integer> create(@Valid @RequestBody Create body, HttpServletRequest request) {
        int uid = currentUser.getUserId(request);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent("mobile:post:cooldown:" + uid, "1", Duration.ofSeconds(30))))
            throw new BusinessException("Please wait before posting again.");
        Posts post = new Posts();
        post.setAuthor(uid); post.setType("customer"); post.setContent(body.content().trim());
        post.setMedia(""); post.setDatesent(Timestamp.from(Instant.now()));
        posts.save(post);
        jdbc.update("INSERT INTO mobile_post_review (pid,status) VALUES (?,'pending')", post.getPid());
        return BackMsg.success(post.getPid());
    }

    private int author(int pid) {
        var authors = jdbc.queryForList("SELECT p.author FROM posts p JOIN mobile_post_review r ON r.pid=p.pid " +
                "WHERE p.pid=? AND r.status='approved'", Integer.class, pid);
        if (authors.isEmpty()) throw new BusinessException("Post unavailable.");
        return authors.get(0);
    }

    @PostMapping("/{pid}/report")
    public BackMsg<String> report(@PathVariable int pid, @Valid @RequestBody Report body, HttpServletRequest request) {
        int uid = currentUser.getUserId(request);
        if (author(pid) == uid) throw new BusinessException("Cannot report your own post.");
        jdbc.update("INSERT INTO mobile_content_report (uid,pid,reason) VALUES (?,?,?) " +
                "ON DUPLICATE KEY UPDATE reason=VALUES(reason)", uid, pid, body.reason());
        return BackMsg.success("Report received.");
    }

    @PostMapping("/{pid}/block")
    public BackMsg<String> block(@PathVariable int pid, HttpServletRequest request) {
        int uid = currentUser.getUserId(request);
        int author = author(pid);
        if (author == uid) throw new BusinessException("Cannot block yourself.");
        jdbc.update("INSERT INTO mobile_blocked_author (uid,author) VALUES (?,?) " +
                "ON DUPLICATE KEY UPDATE author=author", uid, author);
        return BackMsg.success("Author blocked.");
    }

    @GetMapping("/blocked")
    public BackMsg<List<Integer>> blocked(HttpServletRequest request) {
        return BackMsg.success(jdbc.queryForList("SELECT author FROM mobile_blocked_author WHERE uid=? ORDER BY author",
                Integer.class, currentUser.getUserId(request)));
    }

    @DeleteMapping("/blocked/{authorId}")
    public BackMsg<String> unblock(@PathVariable int authorId, HttpServletRequest request) {
        jdbc.update("DELETE FROM mobile_blocked_author WHERE uid=? AND author=?", currentUser.getUserId(request), authorId);
        return BackMsg.success("Author unblocked.");
    }
}
