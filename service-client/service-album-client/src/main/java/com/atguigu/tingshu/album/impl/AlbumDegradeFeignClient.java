package com.atguigu.tingshu.album.impl;


import com.atguigu.tingshu.album.AlbumFeignClient;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.model.album.*;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class AlbumDegradeFeignClient implements AlbumFeignClient {

    @Override
    public Result<AlbumInfo> getAlbumInfoInner(Long id) {
        log.error("[专辑模块]提供远程调用getAlbumInfo服务降级");
        return null;
    }

    @Override
    public Result<BaseCategoryView> getCategoryView(Long category3Id) {
        log.error("[专辑模块]提供远程调用getCategoryView服务降级");
        return null;
    }

    @Override
    public Result<List<BaseCategory3>> innerGetTop7BaseCategory3(Long category1Id) {
        log.error("[专辑模块]提供远程调用方法getTop7BaseCategory3服务降级");
        return null;
    }

    @Override
    public Result<AlbumStatVo> getAlbumStatVo(Long albumId) {
        log.error("[专辑模块]提供远程调用方法getAlbumStatVo服务降级");
        return null;
    }

    @Override
    public Result<List<BaseCategory1>> getAllCategory1() {
        log.error("[专辑模块Feign调用]getAllCategory1异常");
        return null;
    }

    @Override
    public Result<List<TrackInfo>> getWaitBuyTrackInfoList(Long trackId, int trackCount) {
        log.error("[专辑模块]提供远程调用方法getWaitBuyTrackInfoList服务降级");
        return null;
    }

    @Override
    public Result<TrackInfo> getTrackInfo(Long id) {
        log.error("[专辑模块]提供远程调用方法getTrackInfo服务降级");
        return Result.fail();
    }
}
