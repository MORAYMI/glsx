package com.atguigu.tingshu;


import cn.hutool.core.collection.CollectionUtil;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.model.search.AlbumInfoIndex;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@SpringBootTest
public class RangkingTest {

    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private ElasticsearchClient elasticsearchClient;
    private static final String INDEX_NAME = "albuminfo";
    @Test
    public void testSave() throws IOException {

        SearchResponse<AlbumInfoIndex> searchResponse = elasticsearchClient.search(
                s -> s.index(INDEX_NAME)
                        .query( q -> q.term( t -> t.field("category1Id").value(1)))
                        .sort(sort -> sort.field(f -> f.field("playStatNum").order(SortOrder.Desc)))
                        .size(2),
                AlbumInfoIndex.class);

        //获取数据
        List<Hit<AlbumInfoIndex>> hits = searchResponse.hits().hits();
        if(CollectionUtil.isNotEmpty(hits)){
            List<AlbumInfoIndex> list1 = hits.stream().map(hit -> hit.source()).toList();

            List<AlbumInfoIndex> list2 = hits.stream().map(hit -> hit.source()).collect(Collectors.toList());

            System.out.println("");
            //将排行榜信息存入redis
            /*String key = "myranking2:1";
            redisTemplate.opsForHash().put(key, "playStatNum", list);*/
        }
    }
}
