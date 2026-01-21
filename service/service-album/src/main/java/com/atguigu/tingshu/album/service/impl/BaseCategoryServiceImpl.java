package com.atguigu.tingshu.album.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.alibaba.fastjson.JSONObject;
import com.atguigu.tingshu.album.mapper.*;
import com.atguigu.tingshu.album.service.BaseCategoryService;
import com.atguigu.tingshu.common.cache.GuiGuCache;
import com.atguigu.tingshu.model.album.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@SuppressWarnings({"all"})
public class BaseCategoryServiceImpl extends ServiceImpl<BaseCategory1Mapper, BaseCategory1> implements BaseCategoryService {

	@Autowired
	private BaseCategory1Mapper baseCategory1Mapper;

	@Autowired
	private BaseCategory2Mapper baseCategory2Mapper;

	@Autowired
	private BaseCategory3Mapper baseCategory3Mapper;

    @Autowired
    private BaseCategoryViewMapper baseCategoryViewMapper;

/*	@GuiGuCache(prefix = "baseCategoryList:")
	@Override
	public List<JSONObject> getBaseCategoryList() {
		List<BaseCategoryView> baseCategoryList = baseCategoryViewMapper.selectList(null);

		if (CollectionUtil.isEmpty(baseCategoryList)) {
			return new ArrayList<>();
		}
		// 一级分类
		Map<Long, List<BaseCategoryView>> collect1 = baseCategoryList.stream().collect(Collectors.groupingBy(BaseCategoryView::getCategory1Id));
		List<JSONObject> jsonList1 = collect1
				.entrySet().stream().map(entry1 -> {
					// 一级分类下的数据列表
					List<BaseCategoryView> category1List = entry1.getValue();
					// 一级分类下的第一条数据
					BaseCategoryView firstCategory1 = category1List.get(0);
					// 一级分类获取到的具体类别的key与name
					Long category1Id = firstCategory1.getCategory1Id();
					String category1Name = firstCategory1.getCategory1Name();
					// 组装json
					JSONObject category1Json = buildCategoryObject(category1Id, category1Name);
					// 二级分类
					Map<Long, List<BaseCategoryView>> collect2 = category1List.stream().collect(Collectors.groupingBy(BaseCategoryView::getCategory2Id));
					List<JSONObject> jsonList2 = collect2
							.entrySet().stream().map(entry2 -> {
								// 二级分类下的数据列表
								List<BaseCategoryView> category2List = entry2.getValue();
								// 二级分类下的第一条数据
								BaseCategoryView firstCategory2Data = category2List.get(0);
								// 二级分类获取到的具体类别的key与name
								Long category2Id = firstCategory2Data.getCategory2Id();
								String category2Name = firstCategory2Data.getCategory2Name();
								// 组装json
								JSONObject category2Json = buildCategoryObject(category2Id, category2Name);
								// 三级遍历
								List<JSONObject> jsonList3 = category2List
										.stream().map(category3 -> {
											Long category3Id = category3.getCategory3Id();
											String category3Name = category3.getCategory3Name();
											JSONObject category3Json = buildCategoryObject(category3Id, category3Name);
											return category3Json;
										}).collect(Collectors.toList());
								// 存入三级Json
								category2Json.put("categoryChild", jsonList3);
								return category2Json;
							}).collect(Collectors.toList());
					// 存入二级Json
					category1Json.put("categoryChild", jsonList2);
					return category1Json;
				}).collect(Collectors.toList());
		return jsonList1;
    }*/

	@GuiGuCache(prefix = "baseCategoryList:")
	@Override
	public List<JSONObject> getBaseCategoryList() {
		List<BaseCategoryView> baseCategoryList = baseCategoryViewMapper.selectList(null);

		if (CollectionUtil.isEmpty(baseCategoryList)) {
			return new ArrayList<>();
		}

		// 按一级分类ID分组
		Map<Long, List<BaseCategoryView>> category1Group = baseCategoryList.stream()
				.collect(Collectors.groupingBy(BaseCategoryView::getCategory1Id));

		// 构建一级分类JSON列表
		List<JSONObject> category1JsonList = category1Group.entrySet().stream()
				.map(category1Entry -> {
					// 获取当前一级分类下的所有数据
					List<BaseCategoryView> category1Items = category1Entry.getValue();
					// 取第一条数据获取一级分类信息
					BaseCategoryView firstCategory1Item = category1Items.get(0);

					// 提取一级分类ID和名称
					Long category1Id = firstCategory1Item.getCategory1Id();
					String category1Name = firstCategory1Item.getCategory1Name();

					// 构建一级分类JSON对象
					JSONObject category1Json = buildCategoryObject(category1Id, category1Name);

					// 按二级分类ID对一级分类下的数据再次分组
					Map<Long, List<BaseCategoryView>> category2Group = category1Items.stream()
							.collect(Collectors.groupingBy(BaseCategoryView::getCategory2Id));

					// 构建二级分类JSON列表
					List<JSONObject> category2JsonList = category2Group.entrySet().stream()
							.map(category2Entry -> {
								// 获取当前二级分类下的所有数据
								List<BaseCategoryView> category2Items = category2Entry.getValue();
								// 取第一条数据获取二级分类信息
								BaseCategoryView firstCategory2Item = category2Items.get(0);

								// 提取二级分类ID和名称
								Long category2Id = firstCategory2Item.getCategory2Id();
								String category2Name = firstCategory2Item.getCategory2Name();

								// 构建二级分类JSON对象
								JSONObject category2Json = buildCategoryObject(category2Id, category2Name);

								// 构建三级分类JSON列表
								List<JSONObject> category3JsonList = category2Items.stream()
										.map(category3Item -> {
											Long category3Id = category3Item.getCategory3Id();
											String category3Name = category3Item.getCategory3Name();
											return buildCategoryObject(category3Id, category3Name);
										})
										.collect(Collectors.toList());

								// 将三级分类列表添加到二级分类JSON中
								category2Json.put("categoryChild", category3JsonList);
								return category2Json;
							})
							.collect(Collectors.toList());

					// 将二级分类列表添加到一级分类JSON中
					category1Json.put("categoryChild", category2JsonList);
					return category1Json;
				})
				.collect(Collectors.toList());

		return category1JsonList;
	}


	private JSONObject buildCategoryObject(Long categoryId, String categoryName) {
		JSONObject jsonObject = new JSONObject();
		jsonObject.put("categoryId", categoryId);
		jsonObject.put("categoryName", categoryName);
		return jsonObject;
	}

	@Autowired
	private BaseAttributeMapper baseAttributeMapper;

	@GuiGuCache(prefix = "category1Id:attributes:")
	@Override
	public List<BaseAttribute> getAttributesByCategory1Id(Long category1Id) {
		//调用持久层动态SQL完成一对多查询
		return baseAttributeMapper.getAttributesByCategory1Id(category1Id);
	}

	/**
	 * 根据三级分ID（专辑视图主键）查询专辑信息
	 *
	 * @param category3Id
	 * @return
	 */
	@GuiGuCache(prefix = "category3View:")
	@Override
	public BaseCategoryView getCategoryView(Long category3Id) {
		return baseCategoryViewMapper.selectById(category3Id);
	}

	/**
	 * 查询指定1级分类下置顶前7个三级分类集
	 *
	 * @param category1Id 1级分类ID
	 * @return
	 */
	@GuiGuCache(prefix = "baseCategory3Top7:")
	@Override
	public List<BaseCategory3> getTop7BaseCategory3(Long category1Id) {
		//1.根据一级分类ID查询二级分类集合，得到二级分类ID集合
		LambdaQueryWrapper<BaseCategory2> queryWrapper = new LambdaQueryWrapper<>();
		queryWrapper.eq(BaseCategory2::getCategory1Id, category1Id);
		queryWrapper.select(BaseCategory2::getId);

		List<BaseCategory2> baseCategory2List = baseCategory2Mapper.selectList(queryWrapper);

		if (CollectionUtil.isNotEmpty(baseCategory2List)) {
			List<Long> baseCategory2IdList = baseCategory2List.stream().map(baseCategory2 -> baseCategory2.getId()).collect(Collectors.toList());
			//2.根据二级分类ID集合查询三级分类列表获取置顶前7个三级分类集合
			LambdaQueryWrapper<BaseCategory3> baseCategory3LambdaQueryWrapper = new LambdaQueryWrapper<>();
			//2.1 查询二级分类下包含三级分类
			baseCategory3LambdaQueryWrapper.in(BaseCategory3::getCategory2Id, baseCategory2IdList);
			//2.2 查询需要置顶的三级分类
			baseCategory3LambdaQueryWrapper.eq(BaseCategory3::getIsTop, 1);
			//2.3 根据序号排序 升序排
			baseCategory3LambdaQueryWrapper.orderByAsc(BaseCategory3::getOrderNum);
			//2.4 截取前7个 SQL+limit 7
			baseCategory3LambdaQueryWrapper.last("limit 7");
			return baseCategory3Mapper.selectList(baseCategory3LambdaQueryWrapper);
		}
		return null;
	}

	/**
	 * 根据1级分类对象查询包含二级分类（包含三级分类）
	 *
	 * @param category1Id
	 * @return
	 */
	@GuiGuCache(prefix = "baseCategoryListByCategory1Id:")
	@Override
	public JSONObject getBaseCategoryListByCategory1Id(Long category1Id) {
		//1.根据1级分类ID查询分类视图得到一级分类列表
		LambdaQueryWrapper<BaseCategoryView> queryWrapper = new LambdaQueryWrapper<>();
		queryWrapper.eq(BaseCategoryView::getCategory1Id, category1Id);
		List<BaseCategoryView> baseCategory1List = baseCategoryViewMapper.selectList(queryWrapper);
		//2.处理一级分类对象 封装一级分类对象包含ID，分类名称
		if (CollectionUtil.isNotEmpty(baseCategory1List)) {
			//2.1 构建一级分类对象 封装ID，名称
			JSONObject jsonObject1 = new JSONObject();
			jsonObject1.put("categoryId", baseCategory1List.get(0).getCategory1Id());
			jsonObject1.put("categoryName", baseCategory1List.get(0).getCategory1Name());
			//3.处理一级分类下二级分类
			//3.1 将一级分类集合再按照二级分类ID分组得到Map Map中key:二级分类ID，Map中Value二级分类集合
			Map<Long, List<BaseCategoryView>> category2Map = baseCategory1List.stream().collect(Collectors.groupingBy(BaseCategoryView::getCategory2Id));
			//3.2 遍历Map每遍历一次Map封装二级分类JSON对象
			List<JSONObject> jsonObject2List = new ArrayList<>();
			for (Map.Entry<Long, List<BaseCategoryView>> entry2 : category2Map.entrySet()) {
				//3.3 构建二级分类对象，封装二级分类ID及名称
				JSONObject jsonObject2 = new JSONObject();
				jsonObject2.put("categoryId", entry2.getKey());
				jsonObject2.put("categoryName", entry2.getValue().get(0).getCategory2Name());
				jsonObject2List.add(jsonObject2);
				//4.处理二级分类下三级分类
				//4.1 遍历二级分类列表，没遍历一条记录构建三级分类对象
				List<JSONObject> jsonObject3List = new ArrayList<>();
				for (BaseCategoryView baseCategoryView : entry2.getValue()) {
					//4.2 构建三级分类对象，封装三级分类ID名称
					JSONObject jsonObject3 = new JSONObject();
					jsonObject3.put("categoryId", baseCategoryView.getCategory3Id());
					jsonObject3.put("categoryName", baseCategoryView.getCategory3Name());
					jsonObject3List.add(jsonObject3);
				}
				//4.3 将三级分类集合放入二级分类对象中
				jsonObject2.put("categoryChild", jsonObject3List);
			}
			//3.3 将二级分类集合放入一级分类对象中
			jsonObject1.put("categoryChild", jsonObject2List);
			return jsonObject1;
		}
		return null;
	}

}
