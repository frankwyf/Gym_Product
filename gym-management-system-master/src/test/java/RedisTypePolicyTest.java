import com.gym.framework.config.FastJson2JsonRedisSerializer;
import com.gym.framework.security.LoginUser;
import com.gym.project.system.domain.*;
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
    private final FastJson2JsonRedisSerializer<Object> serializer = new FastJson2JsonRedisSerializer<>(Object.class);
    @Test void roundTripsSessionDictionaryAndSimpleValues() {
        SysUser user = new SysUser();
        user.setUserId(12L);
        user.setUserName("test-user");
        SysDept dept = new SysDept();
        dept.setDeptId(5L);
        user.setDept(dept);
        SysRole role = new SysRole();
        role.setRoleId(2L);
        user.setRoles(new ArrayList<>(List.of(role)));
        user.setRoleIds(new Long[]{2L});
        LoginUser session = new LoginUser(user, new HashSet<>(Set.of("member")));
        LoginUser restored = (LoginUser) serializer.deserialize(serializer.serialize(session));
        assertEquals("test-user", restored.getUsername());
        assertEquals(5L, restored.getUser().getDept().getDeptId());
        assertEquals(2L, restored.getUser().getRoles().get(0).getRoleId());
        assertArrayEquals(new Long[]{2L}, restored.getUser().getRoleIds());
        assertTrue(restored.getPermissions().contains("member"));
        SysDictData dict = new SysDictData();
        dict.setDictLabel("Active");
        List<?> restoredDict = (List<?>) serializer.deserialize(serializer.serialize(new ArrayList<>(List.of(dict))));
        assertEquals("Active", ((SysDictData) restoredDict.get(0)).getDictLabel());
        Map<String, Object> map = new HashMap<>();
        map.put("url", "/test");
        assertEquals(map, serializer.deserialize(serializer.serialize(map)));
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
