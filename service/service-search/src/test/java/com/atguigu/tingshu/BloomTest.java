package com.atguigu.tingshu;

import com.atguigu.tingshu.common.constant.RedisConstant;
import org.junit.jupiter.api.Test;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class BloomTest {


    @Autowired
    private RedissonClient redissonClient;

    @Test
    public void addToBloom1(){

        RBloomFilter<Long> bloomFilter = redissonClient.getBloomFilter(RedisConstant.ALBUM_BLOOM_FILTER);
        bloomFilter.add(1577L);

    }

    @Test
    public void addToBloom(){

        RBloomFilter<Long> bloomFilter = redissonClient.getBloomFilter(RedisConstant.ALBUM_BLOOM_FILTER);
        bloomFilter.add(1577L);

    }

}
