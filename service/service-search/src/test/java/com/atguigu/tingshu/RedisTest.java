package com.atguigu.tingshu;


import lombok.Data;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

import java.io.Serializable;

@SpringBootTest
public class RedisTest {

    @Autowired
    private RedisTemplate redisTemplate;

    /*@Test
    public void testRedisSave(){
        User user = new User();
        user.setId(1);
        user.setName("张三");

        redisTemplate.opsForValue().set("user:3", user);
    }*/

    /*@Test
    public void testRedisRead(){

        User user2 = (User)redisTemplate.opsForValue().get("user:2");
        System.out.println(user2);
    }*/


    @Test
    public void testRedisSaveString(){

        String code = "123456";
        redisTemplate.opsForValue().set("code1", code);
    }
}

@Data
class User implements Serializable {
    private Integer id;
    private String name;
}
