package com.atguigu.tingshu.album.service;

import com.atguigu.tingshu.model.album.TrackInfo;
import com.atguigu.tingshu.query.album.TrackInfoQuery;
import com.atguigu.tingshu.vo.album.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;
import java.util.Map;

public interface TrackInfoService extends IService<TrackInfo> {

    /**
     * 保存专辑下声音
     * @param trackInfoVo 声音信息VO对象
     * @return
     */
    void saveTrackInfo(TrackInfoVo trackInfoVo);

    /**
     * 分页获取当前登录用户声音列表
     * @param pageInfo MP分页对象
     * @param trackInfoQuery 查询声音条件对象
     * @return
     */
    Page<TrackListVo> getUserTrackByPage(Page<TrackListVo> pageInfo, TrackInfoQuery trackInfoQuery);

    /**
     * 修改声音
     * @param id 声音ID
     * @param trackInfoVo 声音VO对象
     */
    void updateTrackInfo(Long id, TrackInfoVo trackInfoVo);

    /**
     * 根据ID删除声音
     * @param id 声音ID
     * @return
     */

    void removeTrackInfo(Long id);

    /**
     * 用于小程序端专辑页面展示分页声音列表，动态根据用户展示声音付费标识
     *
     * @param pageInfo MP分页对象
     * @param albumId 专辑ID
     * @param userId 用户ID
     * @return
     */
    Page<AlbumTrackListVo> getAlbumTrackPage(Page<AlbumTrackListVo> pageInfo, Long albumId, Long userId);

    /**
     * MQ监听更新声音统计信息
     * @param mqVo
     */
    void updateTrackStat(TrackStatMqVo mqVo);

    /**
     * 根据声音ID，查询声音统计信息
     * @param trackId
     * @return
     */
    TrackStatVo getTrackStatVo(Long trackId);

    /**
     * 获取当前用户分集购买声音列表
     *
     * @param trackId 声音ID
     * @return [{name:"本集", price:0.2, trackCount:1},{name:"后10集", price:2, trackCount:10},...,{name:"全集", price:*, trackCount:*}]
     */
    List<Map<String, Object>> getUserWaitBuyTrackPayList(Long trackId);

    /**
     * 查询当前用户待购买声音列表（加用户已购买声音排除掉）
     *
     * @param userId 用户ID
     * @param trackId    声音ID
     * @param trackCount 数量
     * @return
     */
    List<TrackInfo> getWaitBuyTrackInfoList(Long userId, Long trackId, int trackCount);
}
