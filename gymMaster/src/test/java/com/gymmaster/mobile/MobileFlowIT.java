package com.gymmaster.mobile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymmaster.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Runs only against the disposable CI MySQL and Redis services. */
@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "MOBILE_INTEGRATION_TEST", matches = "1")
class MobileFlowIT {
    @Autowired JdbcTemplate db;
    @Autowired MobileBookingService bookings;
    @Autowired PasswordEncoder passwords;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean JavaMailSender mail;
    @MockBean com.gymmaster.operations.AdminAccessClient adminAccess;

    @Test void operationsPermissionMatrix() throws Exception {
        when(adminAccess.verify(isNull())).thenThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNAUTHORIZED));
        usingOperationsPermissions("Bearer reader", java.util.Set.of("gym:venue:read:all", "gym:course:read:all",
                "gym:reservation:read:all"));
        usingOperationsPermissions("Bearer editor", java.util.Set.of("*:*:*"));
        usingOperationsPermissions("Bearer scoped", java.util.Set.of("gym:venue:edit"));
        String member = login("member101", "test-password-123");
        mvc.perform(get("/ops/v1/venue/getAvailableVenues")).andExpect(status().isUnauthorized());
        mvc.perform(get("/ops/v1/venue/getAvailableVenues").header("token", member))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/ops/v1/venue/getAvailableVenues").header("Authorization", "Bearer reader"))
                .andExpect(status().isOk());
        mvc.perform(get("/ops/v1/until/allCourses").header("Authorization", "Bearer reader"))
                .andExpect(status().isOk());
        mvc.perform(get("/ops/v1/reservation/page").header("Authorization", "Bearer reader"))
                .andExpect(status().isOk());
        String edit = "{\"vid\":1,\"price\":45,\"description\":\"Updated\"}";
        for (String token : new String[]{"Bearer reader", "Bearer scoped"}) {
            mvc.perform(put("/ops/v1/venue/edit").header("Authorization", token)
                    .contentType("application/json").content(edit)).andExpect(status().isForbidden());
        }
        mvc.perform(put("/ops/v1/venue/edit").header("Authorization", "Bearer editor")
                .contentType("application/json").content(edit)).andExpect(status().isOk());
        assertEquals(45, db.queryForObject("SELECT price FROM venue WHERE vid=1", Integer.class));
        for (String path : new String[]{"/coach/page", "/employee/page", "/manager/page", "/reservation/page",
                "/until/allPosts"}) {
            mvc.perform(get(path).header("token", member)).andExpect(status().isForbidden());
        }
        mvc.perform(put("/venue/edit").header("token", member).contentType("application/json")
                .content(edit)).andExpect(status().isForbidden());
        mvc.perform(put("/reservation/update").header("token", member)
                .contentType("application/json").content("{}")).andExpect(status().isForbidden());
    }

    private void usingOperationsPermissions(String bearer, java.util.Set<String> permissions) {
        when(adminAccess.verify(bearer)).thenReturn(new com.gymmaster.operations.AdminAccessClient.Access(2, permissions));
    }


    @BeforeEach void seed() {
        assertEquals("gymmaster_ci", db.queryForObject("SELECT DATABASE()", String.class),
                "Refusing to modify a database other than the disposable CI database");
        for (String table : new String[]{"mobile_content_report", "mobile_blocked_author", "mobile_post_review",
                "mobile_booking_request", "mobile_account_deletion_request", "posts", "bill", "reservation",
                "account", "goal", "customer", "venue", "facility", "course", "coach"}) db.update("DELETE FROM " + table);
        String hash = passwords.encode("test-password-123");
        for (int n = 0; n < 2; n++) {
            int uid = 101 + n;
            db.update("INSERT INTO customer(uid,username,password,profile,first_name,last_name,email,membership) VALUES (?,?,?,?,?,?,?,?)",
                    uid, "member" + uid, hash, "default.png", "Test", "Member", "member" + uid + "@example.test", "free trail");
            db.update("INSERT INTO account(aid,uid,balance,method,is_active) VALUES (?,?,100,'Wallet',1)", 201 + n, uid);
        }
        db.update("INSERT INTO facility(fid,fname) VALUES (1,'Pool')");
        db.update("INSERT INTO venue(vid,fid,vname,price,status,capacity) VALUES (1,1,'Lane',40,'available',1)");
    }

    private String postJson(String path, Object body, String token) throws Exception {
        var req = post(path).contentType("application/json").content(json.writeValueAsString(body));
        if (token != null) req.header("token", token);
        return mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private String login(String username, String password) throws Exception {
        var result = json.readTree(postJson("/loginCus/login", Map.of("username", username, "password", password), null));
        assertEquals(1, result.path("code").asInt(), result.toString());
        return result.path("data").path("token").asText();
    }

    private String code() {
        var captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, atLeastOnce()).send(captor.capture());
        String text = captor.getAllValues().get(captor.getAllValues().size() - 1).getText();
        var match = Pattern.compile("[0-9]{8}").matcher(text);
        assertTrue(match.find());
        return match.group();
    }

    @Test void publicCoachResponsesExcludeCredentialsAndSalary() throws Exception {
        db.update("INSERT INTO coach(coaid,username,password,first_name,last_name,intro,salary) " +
                "VALUES (1,'coach','private-hash','Test','Coach','Hello',1234)");
        db.update("INSERT INTO course(couid,coaid,price,type,description) VALUES (1,1,10,'Yoga','Description')");
        mvc.perform(get("/until/coaches")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].cname").value("Test Coach"))
                .andExpect(jsonPath("$.data[0].password").doesNotExist())
                .andExpect(jsonPath("$.data[0].salary").doesNotExist());
        mvc.perform(get("/until/specificCourse").param("courseID", "1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coach.password").doesNotExist())
                .andExpect(jsonPath("$.data.coach.salary").doesNotExist())
                .andExpect(jsonPath("$.data.content").value("Description"));
    }

    @Test void registrationResetAndSessionRevocation() throws Exception {
        String name = "new" + UUID.randomUUID().toString().substring(0, 8);
        String email = name + "@example.test";
        String response = postJson("/mobile/v1/auth/code", Map.of("purpose", "REGISTER", "username", name, "email", email), null);
        String verifyCode = code();
        assertFalse(response.contains(verifyCode));
        var registration = Map.of("username", name, "email", email, "password", "test-password-123",
                "firstName", "Test", "lastName", "Member", "code", verifyCode);
        assertEquals(1, json.readTree(postJson("/mobile/v1/auth/register", registration, null)).path("code").asInt());
        String token = login(name, "test-password-123");
        mvc.perform(get("/customer/CheckInformation").header("token", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customer.password").doesNotExist());
        postJson("/mobile/v1/auth/code", Map.of("purpose", "RESET", "username", name, "email", email), null);
        var reset = Map.of("username", name, "email", email, "password", "new-password-456", "code", code());
        assertEquals(1, json.readTree(postJson("/mobile/v1/auth/reset", reset, null)).path("code").asInt());
        mvc.perform(get("/customer/getuid").header("token", token)).andExpect(status().isUnauthorized());
        assertFalse(login(name, "new-password-456").isEmpty());
    }

    @Test void bookingIsIdempotentAndCannotUseAnotherWallet() {
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1);
        UUID id = UUID.randomUUID();
        assertThrows(BusinessException.class, () -> bookings.book(101, UUID.randomUUID(), 1, date, 1, 202, new BigDecimal("40")));
        var first = bookings.book(101, id, 1, date, 1, 201, new BigDecimal("40"));
        var again = bookings.book(101, id, 1, date, 1, 201, new BigDecimal("40.00"));
        assertEquals(first, again);
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM reservation", Integer.class));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM bill", Integer.class));
        assertEquals(new BigDecimal("60.00"), db.queryForObject("SELECT balance FROM account WHERE aid=201", BigDecimal.class));
    }

    @Test void onlyOneConcurrentBookingGetsTheLastPlace() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> a = () -> attempt(start, 101, 201, date);
            Callable<Boolean> b = () -> attempt(start, 102, 202, date);
            var one = pool.submit(a); var two = pool.submit(b); start.countDown();
            int successes = (one.get(20, TimeUnit.SECONDS) ? 1 : 0) + (two.get(20, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes);
            assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM reservation", Integer.class));
            assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM bill", Integer.class));
        } finally { pool.shutdownNow(); }
    }

    private int requestStatus(String path, String token, Object body) throws Exception {
        var request = post(path).contentType("application/json").content(json.writeValueAsString(body));
        if (token != null) request.header("token", token);
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test void blockAndBookingCompeteForTheSamePlace() throws Exception {
        usingOperationsPermissions("Bearer operator", java.util.Set.of("gym:reservation:edit:all"));
        String member = login("member101", "test-password-123");
        String date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1).toString();
        var booking = Map.of("requestId", UUID.randomUUID(), "venueId", 1, "date", date,
                "period", 1, "accountId", 201, "expectedAmount", 40);
        var block = Map.of("venueId", 1, "date", date, "period", 1);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var memberResult = pool.submit(() -> { start.await(); return requestStatus("/mobile/v1/bookings", member, booking); });
            var operatorResult = pool.submit(() -> {
                start.await();
                return mvc.perform(post("/ops/v1/reservation/block").header("Authorization", "Bearer operator")
                        .contentType("application/json").content(json.writeValueAsString(block)))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            int memberStatus = memberResult.get(20, TimeUnit.SECONDS);
            int operatorStatus = operatorResult.get(20, TimeUnit.SECONDS);
            assertTrue((memberStatus == 200 && operatorStatus == 422)
                    || (memberStatus == 422 && operatorStatus == 200));
            assertEquals(1, db.queryForObject("SELECT SUM(amount) FROM reservation WHERE status='valid'", Integer.class));
            assertEquals(memberStatus == 200 ? 1 : 0, db.queryForObject("SELECT COUNT(*) FROM bill", Integer.class));
        } finally { pool.shutdownNow(); }
    }

    @Test void bookingHttpRetryAndPriceChangePreserveLedger() throws Exception {
        String member = login("member101", "test-password-123");
        String date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1).toString();
        var id = UUID.randomUUID();
        var booking = Map.of("requestId", id, "venueId", 1, "date", date, "period", 1,
                "accountId", 201, "expectedAmount", 40);
        db.update("UPDATE venue SET price=41 WHERE vid=1");
        mvc.perform(post("/mobile/v1/bookings").header("token", member).contentType("application/json")
                .content(json.writeValueAsString(booking))).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.map.errorCode").value("PRICE_CHANGED"));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM mobile_booking_request", Integer.class));
        db.update("UPDATE venue SET price=40 WHERE vid=1");
        String first = postJson("/mobile/v1/bookings", booking, member);
        String retry = postJson("/mobile/v1/bookings", booking, member);
        assertEquals(json.readTree(first).path("data"), json.readTree(retry).path("data"));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM bill", Integer.class));
        assertEquals(new BigDecimal("60.00"), db.queryForObject("SELECT balance FROM account WHERE aid=201", BigDecimal.class));
    }

    @Test void billFailureRollsBackBookingAndBalance() throws Exception {
        String member = login("member101", "test-password-123");
        var booking = Map.of("requestId", UUID.randomUUID(), "venueId", 1,
                "date", LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1).toString(),
                "period", 1, "accountId", 201, "expectedAmount", 40);
        db.execute("CREATE TRIGGER test_bill_failure BEFORE INSERT ON bill FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='synthetic failure'");
        try {
            assertEquals(500, requestStatus("/mobile/v1/bookings", member, booking));
            for (String table : new String[]{"reservation", "bill", "mobile_booking_request"})
                assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
            assertEquals(new BigDecimal("100.00"), db.queryForObject("SELECT balance FROM account WHERE aid=201", BigDecimal.class));
        } finally { db.execute("DROP TRIGGER IF EXISTS test_bill_failure"); }
    }

    private boolean attempt(CountDownLatch start, int uid, int account, LocalDate date) throws Exception {
        start.await();
        try { bookings.book(uid, UUID.randomUUID(), 1, date, 1, account, new BigDecimal("40")); return true; }
        catch (BusinessException expected) { return false; }
    }

    @Test void reviewReportBlockAndDeletionAreAccountScoped() throws Exception {
        String a = login("member101", "test-password-123");
        String b = login("member102", "test-password-123");
        var created = json.readTree(postJson("/mobile/v1/community", Map.of("content", "Synthetic post"), a));
        int pid = created.path("data").asInt();
        mvc.perform(get("/mobile/v1/community").header("token", b)).andExpect(jsonPath("$.data.length()").value(0));
        db.update("UPDATE mobile_post_review SET status='approved' WHERE pid=?", pid);
        mvc.perform(get("/mobile/v1/community").header("token", b)).andExpect(jsonPath("$.data.length()").value(1));
        postJson("/mobile/v1/community/" + pid + "/report", Map.of("reason", "spam"), b);
        mvc.perform(get("/mobile/v1/community").header("token", b)).andExpect(jsonPath("$.data.length()").value(0));
        postJson("/mobile/v1/community/" + pid + "/block", Map.of(), b);
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM mobile_blocked_author WHERE uid=102 AND author=101", Integer.class));
        var deletion = json.readTree(postJson("/mobile/v1/auth/deletion-request", Map.of("password", "test-password-123"), b));
        assertEquals(1, deletion.path("code").asInt());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM mobile_account_deletion_request WHERE uid=102", Integer.class));
        mvc.perform(get("/customer/getuid").header("token", b)).andExpect(status().isUnauthorized());
    }
}
