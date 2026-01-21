package com.atguigu.tingshu.order.client;

import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.order.client.impl.SearchDegradeFeignClient;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * <p>
 * 搜索模块远程调用API接口
 * </p>
 *
 * @author atguigu
 */
@FeignClient(value = "service-order", path = "/api/search", fallback = SearchDegradeFeignClient.class)
public interface SearchFeignClient {

    /**
     * 更新排行榜
     * @return
     */
    @GetMapping("/albumInfo/updateLatelyAlbumRanking")
    Result updateLatelyAlbumRanking();
}
