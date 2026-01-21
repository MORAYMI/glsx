package com.atguigu.tingshu.order.client.impl;

import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.order.client.SearchFeignClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SearchDegradeFeignClient implements SearchFeignClient{

    @Override
    public Result updateLatelyAlbumRanking() {
        return null;
    }

}
