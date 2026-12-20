import com.gymmaster.utils.FastJsonRedisSerializer;
import com.gymmaster.entity.Customer;
import com.gymmaster.entity.LoginUser;
import com.alibaba.fastjson.parser.ParserConfig;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.SerializationException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

public class RedisTypePolicyTest {
    public static class UnexpectedType {
        static int constructions;
        public String value;
        public UnexpectedType() { constructions++; }
    }
    private final FastJsonRedisSerializer<Object> serializer = new FastJsonRedisSerializer<>(Object.class);
    @Test void roundTripsSessionAndSimpleValues() {
        Customer customer = new Customer();
        customer.setUid(12);
        customer.setUsername("test-user");
        customer.setJoindate(java.sql.Date.valueOf("2024-01-02"));
        LoginUser user = new LoginUser(customer, new ArrayList<>(List.of("member")));
        user.getAuthorities();
        LoginUser restored = (LoginUser) serializer.deserialize(serializer.serialize(user));
        assertEquals(12, restored.getCustomer().getUid());
        assertEquals("test-user", restored.getUsername());
        assertEquals(List.of("member"), restored.getPermissions());
        assertEquals("code", serializer.deserialize(serializer.serialize("code")));
        assertNull(serializer.deserialize(new byte[0]));
    }
    @Test void rejectsUnapprovedTypesWithoutChangingGlobalParser() {
        UnexpectedType.constructions = 0;
        assertFalse(ParserConfig.getGlobalInstance().isAutoTypeSupport());
        String type = UnexpectedType.class.getName();
        for (String input : List.of(
                "{\"@type\":\"" + type + "\",\"value\":\"x\"}",
                "{\"nested\":{\"@type\":\"" + type + "\",\"value\":\"x\"}}",
                "{\"nested\":{\"\\u0040type\":\"" + type + "\"}}")) {
            assertThrows(SerializationException.class, () -> serializer.deserialize(input.getBytes(StandardCharsets.UTF_8)));
        }
        assertEquals(0, UnexpectedType.constructions);
    }
}
