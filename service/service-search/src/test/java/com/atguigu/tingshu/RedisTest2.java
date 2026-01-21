package com.atguigu.tingshu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

@SpringBootTest
public class RedisTest2 {

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Test
    public void testRedisReadString(){

        String code = "123456";
        //Integer codeFromRedis = (Integer)redisTemplate.opsForValue().get("code");
        String codeFromRedis = redisTemplate.opsForValue().get("code1");

        if(code.equals(codeFromRedis.toString())){
            System.out.println("验证码一致");
        }else{
            System.out.println("验证码不一致");
        }
    }
}
