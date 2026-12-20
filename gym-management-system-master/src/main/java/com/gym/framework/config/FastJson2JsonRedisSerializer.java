package com.gym.framework.config;

import com.gym.framework.security.LoginUser;
import com.gym.project.system.domain.*;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.parser.ParserConfig;
import com.alibaba.fastjson.serializer.SerializerFeature;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FastJson2JsonRedisSerializer<T> implements RedisSerializer<T>
{
    private static final Map<String, Class<?>> ALLOWED_TYPES = Stream.of(
            String.class, Boolean.class, Integer.class, Long.class, Double.class,
            Date.class, java.sql.Date.class, java.sql.Timestamp.class,
            ArrayList.class, LinkedList.class, HashMap.class, LinkedHashMap.class,
            HashSet.class, LinkedHashSet.class, TreeMap.class, TreeSet.class,
            String[].class, Long[].class, Integer[].class, byte[].class,
            LoginUser.class, SysUser.class, SysRole.class, SysDept.class, SysPost.class, SysMenu.class, SysDictData.class)
            .collect(Collectors.toUnmodifiableMap(Class::getName, Function.identity()));
    private static final ParserConfig PARSER = createParser();
    private final Class<T> clazz;

    private static ParserConfig createParser()
    {
        ParserConfig config = new ParserConfig();
        config.setSafeMode(true);
        config.addAutoTypeCheckHandler((name, expected, features) -> {
            Class<?> type = ALLOWED_TYPES.get(name);
            if (type == null || (expected != null && !expected.isAssignableFrom(type)))
            {
                throw new JSONException("Unsupported Redis type");
            }
            return type;
        });
        return config;
    }

    public FastJson2JsonRedisSerializer(Class<T> clazz)
    {
        this.clazz = clazz;
    }

    @Override
    public byte[] serialize(T value) throws SerializationException
    {
        if (value == null) return new byte[0];
        try
        {
            return JSON.toJSONString(value, SerializerFeature.WriteClassName).getBytes(StandardCharsets.UTF_8);
        }
        catch (RuntimeException e)
        {
            throw new SerializationException("Cannot serialize Redis value", e);
        }
    }

    @Override
    public T deserialize(byte[] bytes) throws SerializationException
    {
        if (bytes == null || bytes.length == 0) return null;
        try
        {
            return JSON.parseObject(new String(bytes, StandardCharsets.UTF_8), clazz, PARSER);
        }
        catch (RuntimeException e)
        {
            throw new SerializationException("Cannot deserialize Redis value", e);
        }
    }
}
