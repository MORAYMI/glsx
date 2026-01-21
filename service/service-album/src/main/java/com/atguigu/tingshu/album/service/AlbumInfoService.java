package com.atguigu.tingshu.album.service;

import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.query.album.AlbumInfoQuery;
import com.atguigu.tingshu.vo.album.AlbumInfoVo;
import com.atguigu.tingshu.vo.album.AlbumListVo;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface AlbumInfoService extends IService<AlbumInfo> {

    /**
     * 保存专辑
     * @param albumInfoVo 专辑信息VO对象
     */
    void saveAlbumInfo(AlbumInfoVo albumInfoVo);

    /**
     * 查询当前用户专辑分页列表
     * @param pageInfo 分页对象
     * @param albumInfoQuery 查询条件对象
     * @return
     */
    Page<AlbumListVo> getUserAlbumPage(Page<AlbumListVo> pageInfo, AlbumInfoQuery albumInfoQuery);

    /**
     * 根据专辑ID查询专辑信息（包含专辑标签及值）
     * @param id 专辑ID
     * @return
     */
    AlbumInfo getAlbumInfo(Long id);

    /***
     * 根据专辑ID查询专辑信息包含专辑标签列表(基础)
     * @param id 专辑ID
     * @return
     */
    AlbumInfo getAlbumInfoFromDB(Long id);

    /**
     * 修改专辑信息
     * @param id 专辑ID
     * @param albumInfoVo 修改专辑信息VO对象
     * @return
     */
    void updateAlbumInfo(Long id, AlbumInfoVo albumInfoVo);

    /**
     * 根据专辑ID删除专辑
     * @param id
     * @return
     */
    void removeAlbumInfo(Long id);

    /**
     * 查询当指定用户专辑列表
     * @param
     * @return
     */
    List<AlbumInfo> getUserAllAlbumList();

    /**
     * 根据专辑ID查询专辑统计信息
     *
     * @param albumId
     * @return
     */
    AlbumStatVo getAlbumStatVo(Long albumId);

}
