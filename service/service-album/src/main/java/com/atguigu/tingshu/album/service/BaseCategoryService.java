package com.atguigu.tingshu.album.service;

import com.alibaba.fastjson.JSONObject;
import com.atguigu.tingshu.model.album.BaseAttribute;
import com.atguigu.tingshu.model.album.BaseCategory1;
import com.atguigu.tingshu.model.album.BaseCategory3;
import com.atguigu.tingshu.model.album.BaseCategoryView;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface BaseCategoryService extends IService<BaseCategory1> {

    /**
     * 查询所有分类
     * @param
     * @return
     */
    List<JSONObject> getBaseCategoryList();

    /**
     * 根据一级分类ID查询分类专辑标签列表
     * @param category1Id
     * @return
     */
    List<BaseAttribute> getAttributesByCategory1Id(Long category1Id);

    /**
     * 根据三级分类ID查询分类视图对象
     * @param category3Id
     * @return
     */
    BaseCategoryView getCategoryView(Long category3Id);

    /**
     * 查询指定1级分类下置顶前7个三级分类集
     * @param category1Id 1级分类ID
     * @return
     */
    List<BaseCategory3> getTop7BaseCategory3(Long category1Id);

    /**
     * 根据1级分类对象查询包含二级分类（包含三级分类）
     * @param category1Id
     * @return
     */
    JSONObject getBaseCategoryListByCategory1Id(Long category1Id);
}
