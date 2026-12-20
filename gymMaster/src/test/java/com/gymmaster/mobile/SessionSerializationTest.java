package com.gymmaster.mobile;

import com.gymmaster.entity.Customer;
import com.gymmaster.entity.LoginUser;
import com.gymmaster.utils.FastJsonRedisSerializer;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SessionSerializationTest {
    @Test void redisSessionRoundTripPreservesIdentityAndAuthorities() {
        Customer customer = new Customer();
        customer.setUid(17);
        customer.setUsername("synthetic");
        customer.setPassword("synthetic-hash");
        LoginUser user = new LoginUser(customer, new ArrayList<>(List.of("pageEmp")));
        var serializer = new FastJsonRedisSerializer<>(Object.class);
        LoginUser restored = (LoginUser) serializer.deserialize(serializer.serialize(user));
        assertEquals(17, restored.getCustomer().getUid());
        assertEquals("pageEmp", restored.getAuthorities().iterator().next().getAuthority());
        assertEquals("session-id", serializer.deserialize(serializer.serialize("session-id")));
    }
}
