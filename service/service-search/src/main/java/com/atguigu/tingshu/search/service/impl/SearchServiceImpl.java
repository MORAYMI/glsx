package com.atguigu.tingshu.search.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.RandomUtil;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.CompletionSuggestOption;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.core.search.Suggestion;
import co.elastic.clients.json.JsonData;
import com.alibaba.nacos.common.utils.CollectionUtils;
import com.atguigu.tingshu.album.AlbumFeignClient;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.result.ResultCodeEnum;
import com.atguigu.tingshu.common.util.PinYinUtils;
import com.atguigu.tingshu.model.album.*;
import com.atguigu.tingshu.model.search.AlbumInfoIndex;
import com.atguigu.tingshu.model.search.AttributeValueIndex;
import com.atguigu.tingshu.model.search.SuggestIndex;
import com.atguigu.tingshu.query.search.AlbumIndexQuery;
import com.atguigu.tingshu.search.repository.AlbumInfoIndexRepository;
import com.atguigu.tingshu.search.repository.SuggestIndexRepository;
import com.atguigu.tingshu.search.service.SearchService;

import com.atguigu.tingshu.user.client.UserFeignClient;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import com.atguigu.tingshu.vo.search.AlbumInfoIndexVo;
import com.atguigu.tingshu.vo.search.AlbumSearchResponseVo;
import com.atguigu.tingshu.vo.user.UserInfoVo;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.bus.BusRefreshAutoConfiguration;
import org.springframework.data.elasticsearch.core.suggest.Completion;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;


@Slf4j
@Service
@SuppressWarnings({"all"})
public class SearchServiceImpl implements SearchService {

    @Autowired
    private AlbumInfoIndexRepository albumInfoIndexRepository;

    @Autowired
    private AlbumFeignClient albumFeignClient;

    @Autowired
    private UserFeignClient userFeignClient;

    @Autowired
    private ThreadPoolExecutor threadPoolExecutor;

    @Autowired
    private ElasticsearchClient elasticsearchClient;

    private static final String INDEX_NAME = "albuminfo";
    //建议词词库
    private static final String SUCCEST_INDEX_NAME = "suggestinfo";

    @Autowired
    private BusRefreshAutoConfiguration busRefreshAutoConfiguration;

    @Autowired
    private SuggestIndexRepository suggestIndexRepository;

    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private RedissonClient redissonClient;


    @Override
    public void upperAlbum(Long albumId) {

        //1、创建索引对象
        AlbumInfoIndex albumInfoIndex = new AlbumInfoIndex();

        CompletableFuture<AlbumInfo> completableFutureAlbumInfo = CompletableFuture.supplyAsync(() -> {

            //2、从service-album微服务中获取专辑信息：openfeign
            AlbumInfo albumInfo = albumFeignClient.getAlbumInfoInner(albumId).getData();
            //使用断言
            Assert.notNull(albumInfo, "专辑信息不存在，专辑id = {}", albumId);
            BeanUtil.copyProperties(albumInfo, albumInfoIndex);
            //复制标签列表属性
            List<AlbumAttributeValue> albumAttributeValueVoList = albumInfo.getAlbumAttributeValueVoList();
            if (CollectionUtil.isNotEmpty(albumAttributeValueVoList)) {
                List<AttributeValueIndex> list = albumAttributeValueVoList.stream().map(albumAttributeValue -> {

                    AttributeValueIndex attributeValueIndex = new AttributeValueIndex();
                    attributeValueIndex.setAttributeId(albumAttributeValue.getAttributeId());
                    attributeValueIndex.setValueId(albumAttributeValue.getValueId());
                    return attributeValueIndex;
                }).toList();
                albumInfoIndex.setAttributeValueIndexList(list);
            }
            ;

            return albumInfo;
        }, threadPoolExecutor);

        CompletableFuture<Void> completableFutureBaseCategoryView = completableFutureAlbumInfo.thenAcceptAsync(albumInfo -> {

            //3、获取专辑类别信息
            BaseCategoryView baseCategoryView = albumFeignClient.getCategoryView(albumInfo.getCategory3Id()).getData();
            //使用断言
            Assert.notNull(baseCategoryView, "专辑类别不存在，专辑id = {}，分类id = {}", albumId, albumInfo.getCategory3Id());
            albumInfoIndex.setCategory1Id(baseCategoryView.getCategory1Id());
            albumInfoIndex.setCategory2Id(baseCategoryView.getCategory2Id());

        }, threadPoolExecutor);

        CompletableFuture<Void> completableFutureUserInfoVo = completableFutureAlbumInfo.thenAcceptAsync(albumInfo -> {

            //4、获取专辑作者信息
            UserInfoVo userInfoVo = userFeignClient.getUserInfoVoById(albumInfo.getUserId()).getData();
            Assert.notNull(userInfoVo, "用户信息不存在，用户id = {}", albumInfo.getUserId());
            albumInfoIndex.setAnnouncerName(userInfoVo.getNickname());

        }, threadPoolExecutor);


        CompletableFuture<Void> completableFutureStat = CompletableFuture.runAsync(() -> {
            //5、获取统计信息
            /*AlbumStatVo albumStatVo = albumFeignClient.getAlbumStatVo(albumId).getData();
            Assert.notNull(albumStatVo, "专辑统计信息不存在，专辑id = {}", albumId);*/
            int num1 = RandomUtil.randomInt(1000, 2000);
            int num2 = RandomUtil.randomInt(500, 1000);
            int num3 = RandomUtil.randomInt(200, 400);
            int num4 = RandomUtil.randomInt(100, 200);
            albumInfoIndex.setPlayStatNum(num1);
            albumInfoIndex.setBuyStatNum(num2);
            albumInfoIndex.setCommentStatNum(num3);
            albumInfoIndex.setSubscribeStatNum(num4);

            //5.2 基于统计值计算出专辑得分 为不同统计类型设置不同权重
            BigDecimal bigDecimal1 = new BigDecimal(num4).multiply(new BigDecimal("0.4"));
            BigDecimal bigDecimal2 = new BigDecimal(num3).multiply(new BigDecimal("0.3"));
            BigDecimal bigDecimal3 = new BigDecimal(num2).multiply(new BigDecimal("0.2"));
            BigDecimal bigDecimal4 = new BigDecimal(num1).multiply(new BigDecimal("0.1"));
            BigDecimal hotScore = bigDecimal1.add(bigDecimal2).add(bigDecimal3).add(bigDecimal4);
            albumInfoIndex.setHotScore(hotScore.doubleValue());

        }, threadPoolExecutor);

        CompletableFuture.allOf(
                completableFutureAlbumInfo,
                completableFutureBaseCategoryView,
                completableFutureUserInfoVo,
                completableFutureStat
        ).join();

        albumInfoIndexRepository.save(albumInfoIndex);

        //创建补全索引库
        saveSuggestIndex(albumInfoIndex);

        //将新增的商品SKUID存入布隆过滤器
        //获取布隆过滤器，将新增skuID存入布隆过滤器
        RBloomFilter<Long> bloomFilter = redissonClient.getBloomFilter(RedisConstant.ALBUM_BLOOM_FILTER);
        bloomFilter.add(albumId);

    }

    private void saveSuggestIndex(AlbumInfoIndex albumInfoIndex) {

        SuggestIndex suggestIndex = new SuggestIndex();
        suggestIndex.setId(albumInfoIndex.getId().toString());
        suggestIndex.setTitle(albumInfoIndex.getAlbumTitle());
        suggestIndex.setKeyword(new Completion(new String[]{suggestIndex.getTitle()}));
        suggestIndex.setKeywordPinyin(new Completion(new String[]{PinYinUtils.toHanyuPinyin(suggestIndex.getTitle())}));
        suggestIndex.setKeywordSequence(new Completion(new String[]{PinYinUtils.getFirstLetter(suggestIndex.getTitle())}));
        suggestIndexRepository.save(suggestIndex);
    }

    @Override
    public void lowerAlbum(Long albumId) {
        albumInfoIndexRepository.deleteById(albumId);
    }

    @Override
    public AlbumSearchResponseVo search(AlbumIndexQuery albumIndexQuery) {

        try {
            //组织请求对象
            SearchRequest searchRequest = buildDSL(albumIndexQuery);
            System.out.println("DSL：" + searchRequest.toString());

            //发起查询
            SearchResponse<AlbumInfoIndex> searchResponse = elasticsearchClient.search(searchRequest, AlbumInfoIndex.class);

            //组装响应结果
            AlbumSearchResponseVo albumSearchResponseVo = parseResult(searchResponse, albumIndexQuery);

            return albumSearchResponseVo;
        } catch (IOException e) {
            log.error(e.getLocalizedMessage());
            throw new GuiguException(ResultCodeEnum.SERVICE_ERROR);
        }
    }

    private SearchRequest buildDSL(AlbumIndexQuery albumIndexQuery) {

        SearchRequest.Builder builder = new SearchRequest.Builder();
        builder.index(INDEX_NAME);

        //构建最外层的组合条件
        BoolQuery.Builder allBoolQueryBuilder = new BoolQuery.Builder();

        //获取查询关键字
        String keyword = albumIndexQuery.getKeyword();
        if (StringUtils.isNotBlank(keyword)) {

            //构建关键字的组合条件
            BoolQuery.Builder keywordBoolQueryBuilder = new BoolQuery.Builder();
            //标题：模糊
            keywordBoolQueryBuilder.should(
                    s -> s.match(m -> m.field("albumTitle").query(keyword))
            );
            //专辑简介：模糊
            keywordBoolQueryBuilder.should(
                    s -> s.match(m -> m.field("albumIntro").query(keyword))
            );
            //作者：精确
            keywordBoolQueryBuilder.should(
                    s -> s.term(t -> t.field("announcerName").value(keyword))
            );

            allBoolQueryBuilder.must(keywordBoolQueryBuilder.build()._toQuery());
        }

        //构建关键字的组合条件
        BoolQuery.Builder filterBoolQueryBuilder = new BoolQuery.Builder();

        //获取分类id
        Long category1Id = albumIndexQuery.getCategory1Id();
        if (category1Id != null) {
            filterBoolQueryBuilder.filter(
                    f -> f.term(t -> t.field("category1Id").value(category1Id))
            );
        }
        Long category2Id = albumIndexQuery.getCategory2Id();
        if (category2Id != null) {
            filterBoolQueryBuilder.filter(
                    f -> f.term(t -> t.field("category2Id").value(category2Id))
            );
        }

        Long category3Id = albumIndexQuery.getCategory3Id();
        if (category3Id != null) {
            filterBoolQueryBuilder.filter(
                    f -> f.term(t -> t.field("category3Id").value(category3Id))
            );
        }

        //组装嵌套标签列表
        List<String> attributeList = albumIndexQuery.getAttributeList();
        if (CollectionUtil.isNotEmpty(attributeList)) {
            for (String attribute : attributeList) {
                String[] split = attribute.split(":");
                if (split != null && split.length == 2) {

                    filterBoolQueryBuilder.filter(
                            f -> f.nested(n -> n.path("attributeValueIndexList").query(q -> q.bool(b -> b
                                    .must(m -> m.term(t -> t.field("attributeValueIndexList.attributeId").value(split[0])))
                                    .must(m -> m.term(t -> t.field("attributeValueIndexList.valueId").value(split[1]))))))
                    );
                }
            }
        }


        allBoolQueryBuilder.must(filterBoolQueryBuilder.build()._toQuery());

        //组装查询条件
        builder.query(allBoolQueryBuilder.build()._toQuery());

        //组装分页条件
        builder.from((albumIndexQuery.getPageNo() - 1) * albumIndexQuery.getPageSize()).size(albumIndexQuery.getPageSize());

        //组装排序条件
        String order = albumIndexQuery.getOrder();
        if (StringUtils.isNotBlank(order)) {
            String[] split = order.split(":");
            String orderField = "";
            if (split != null && split.length == 2) {
                switch (split[0]) {
                    case "1":
                        orderField = "hotScore";//综合排序
                        break;
                    case "2":
                        orderField = "playStatNum";//播放量
                        break;
                    case "3":
                        orderField = "createTime"; //最近更新
                        break;
                }
            }
            String finalOrderField = orderField;
            builder.sort(s -> s.field(f -> f.field(finalOrderField).order("asc".equals(split[1]) ? SortOrder.Asc : SortOrder.Desc)));

        }

        //如果keyword部位空，则关键字高亮
        if (StringUtils.isNotBlank(keyword)) {
            builder.highlight(h -> h.fields("albumTitle", hf -> hf.preTags("<font color='red'>").postTags("</font>")));
        }

        builder.source(s -> s.filter(f -> f.excludes("category1Id", "category2Id", "category3Id", "attributeValueIndexList.attributeId", "attributeValueIndexList.valueId")));

        return builder.build();
    }

    private AlbumSearchResponseVo parseResult(SearchResponse<AlbumInfoIndex> searchResponse, AlbumIndexQuery albumIndexQuery) {

        long total = searchResponse.hits().total().value();
        Integer pageSize = albumIndexQuery.getPageSize();
        long totalPages = total % pageSize == 0 ? total / pageSize : total / pageSize + 1;


        AlbumSearchResponseVo albumSearchResponseVo = new AlbumSearchResponseVo();
        albumSearchResponseVo.setTotal(total);
        albumSearchResponseVo.setPageSize(pageSize);
        albumSearchResponseVo.setPageNo(albumIndexQuery.getPageNo());
        albumSearchResponseVo.setTotalPages(totalPages);

        List<Hit<AlbumInfoIndex>> hits = searchResponse.hits().hits();
        if (CollectionUtil.isNotEmpty(hits)) {
            List<AlbumInfoIndexVo> voList = hits.stream().map(hit -> {
                AlbumInfoIndex albumInfoIndex = hit.source();
                AlbumInfoIndexVo albumInfoIndexVo = BeanUtil.copyProperties(albumInfoIndex, AlbumInfoIndexVo.class);

                //获取高亮部分
                Map<String, List<String>> highlightMap = hit.highlight();
                if (CollectionUtil.isNotEmpty(highlightMap) && highlightMap.containsKey("albumTitle")) {
                    String albumTitleHighlight = highlightMap.get("albumTitle").get(0);
                    albumInfoIndexVo.setAlbumTitle(albumTitleHighlight);
                }

                return albumInfoIndexVo;
            }).toList();
            albumSearchResponseVo.setList(voList);
        }

        return albumSearchResponseVo;
    }


    @Override
    @SneakyThrows
    public List<Map<String, Object>> getTopCategory3HotAlbumList(Long category1Id) {

        List<Map<String, Object>> result = new ArrayList<>();

        //查询当前一级分类下置顶的前7个三级分类
        /*Result<List<BaseCategory3>> baseCategory3ListResult = albumFeignClient.innerGetTop7BaseCategory3(category1Id);
        if(baseCategory3ListResult.getCode().equals(ResultCodeEnum.FAIL.getCode())){
            throw new GuiguException(ResultCodeEnum.SERVICE_ERROR);
        }*/
        Result<List<BaseCategory3>> baseCategory3ListResult = albumFeignClient.innerGetTop7BaseCategory3(category1Id);
        List<BaseCategory3> baseCategory3List = baseCategory3ListResult.getData();
        Assert.notNull(baseCategory3List, "类别信息获取失败");

        //System.out.println(baseCategory3Map);
        if (CollectionUtil.isNotEmpty(baseCategory3List)) {
            //提升查询效率 将查询的时间复杂度 由 O(n^2) 优化成 O(n)
            Map<Long, BaseCategory3> baseCategory3Map = baseCategory3List.stream().collect(Collectors.toMap(
                    BaseCategory3::getId, baseCategory3 -> baseCategory3
            ));

            //组装类别列表对象
            List<FieldValue> baseCategory3FieldValueList = baseCategory3List.stream().map(baseCategory3 -> {
                return FieldValue.of(baseCategory3.getId());
            }).toList();

            //执行dsl查询

            /*SearchRequest.Builder builder = new SearchRequest.Builder();
            builder.index(INDEX_NAME);
            //一系列的组装 TODO
            SearchRequest searchRequest = builder.build();
            SearchResponse<AlbumInfoIndex> searchResponse = elasticsearchClient.search(searchRequest, AlbumInfoIndex.class);*/
            SearchResponse<AlbumInfoIndex> searchResponse = elasticsearchClient.search(
                    s -> s.index(INDEX_NAME)
                            .query(q -> q.terms(t -> t.field("category3Id").terms(te -> te.value(baseCategory3FieldValueList))))
                            .size(0)
                            .aggregations(
                                    "category3IdAgg",
                                    agg -> agg
                                            .terms(t -> t.field("category3Id").size(10))
                                            .aggregations(
                                                    "top6Agg",
                                                    aggTop6 -> aggTop6.topHits(top -> top.size(6).sort(sort -> sort.field(f -> f.field("hotScore").order(SortOrder.Desc))))
                                            )
                            ),
                    AlbumInfoIndex.class
            );


            Map<String, Aggregate> aggregations = searchResponse.aggregations();
            if (!CollectionUtils.isMapEmpty(aggregations)) {
                List<LongTermsBucket> category3IdAggList = aggregations.get("category3IdAgg").lterms().buckets().array();


                for (LongTermsBucket longTermsBucket : category3IdAggList) {

                    long category3Id = longTermsBucket.key();
                    /*for (BaseCategory3 baseCategory3 : baseCategory3List) {
                        if(baseCategory3.getId().equals(category3Id)){
                            //找到对应category3Id的的 BaseCategory3 对象
                        }
                    }*/
                    BaseCategory3 baseCategory3 = baseCategory3Map.get(category3Id);

                    //组装Map
                    //创建map封装遍历过程中的组
                    Map<String, Object> resultMap = new HashMap<>();
                    resultMap.put("baseCategory3", baseCategory3);


                    Map<String, Aggregate> aggregationsTop6 = longTermsBucket.aggregations();
                    if (!CollectionUtils.isMapEmpty(aggregationsTop6)) {
                        List<Hit<JsonData>> top6AggList = aggregationsTop6.get("top6Agg").topHits().hits().hits();

                        //System.out.println(top6AggList);
                        List<AlbumInfoIndex> albumInfoIndexList = top6AggList.stream().map(data -> data.source().to(AlbumInfoIndex.class)).toList();
                        resultMap.put("list", albumInfoIndexList);
                        result.add(resultMap);
                    }
                }
            }

        }
        return result;
    }

    @Override
    @SneakyThrows
    public List<String> completeSuggest(String keyword) {

        SearchResponse<SuggestIndex> searchResponse = elasticsearchClient.search(
                s -> s.index(SUCCEST_INDEX_NAME).suggest(s1 -> s1
                        .suggesters("mySuggestKeyword", fs -> fs.prefix(keyword).completion(c -> c.field("keyword").size(10)))
                        .suggesters("mySuggestPinyin", fs -> fs.prefix(keyword).completion(c -> c.field("keywordPinyin").size(10)))
                        .suggesters("mySuggestSequence", fs -> fs.prefix(keyword).completion(c -> c.field("keywordSequence").size(10)))
                ),
                SuggestIndex.class
        );

        //使用set去重
        Set<String> set = new LinkedHashSet<>();
        List<String> mySuggestKeywordList = parseSuggestResult("mySuggestKeyword", searchResponse);
        List<String> mySuggestPinyinList = parseSuggestResult("mySuggestPinyin", searchResponse);
        List<String> mySuggestSequenceList = parseSuggestResult("mySuggestSequence", searchResponse);
        set.addAll(mySuggestKeywordList);
        set.addAll(mySuggestPinyinList);
        set.addAll(mySuggestSequenceList);

        //判断结果数量是否超过10
        if (set.size() >= 10) {
            //return new ArrayList<>(set).subList(0, 10);
            return set.stream().limit(10).collect(Collectors.toList());
        }

        //使用全文检索进行模糊查询
        SearchResponse<AlbumInfoIndex> searchResponseAlbumInfo = elasticsearchClient.search(
                s -> s.index(INDEX_NAME).query(q -> q.match(m -> m.field("albumTitle").query(keyword))),
                AlbumInfoIndex.class
        );
        List<Hit<AlbumInfoIndex>> hits = searchResponseAlbumInfo.hits().hits();
        if (CollectionUtil.isNotEmpty(hits)) {
            for (Hit<AlbumInfoIndex> hit : hits) {
                AlbumInfoIndex albumInfoIndex = hit.source();
                String albumTitle = albumInfoIndex.getAlbumTitle();
                set.add(albumTitle);
                if (set.size() >= 10) {
                    break;
                }
            }
        }

        ArrayList<String> list = new ArrayList<>(set);
        return list;
    }

    @Override
    @SneakyThrows
    public void updateLatelyAlbumRanking() {

        //获取专辑的一级类别
        //List<BaseCategory1> category1List = albumFeignClient.getAllCategory1().getData();
        Result<List<BaseCategory1>> category1ListResult = albumFeignClient.getAllCategory1();
        List<BaseCategory1> category1List = category1ListResult.getData();
        Assert.notNull(category1List, category1ListResult.getMessage());

        for (BaseCategory1 baseCategory1 : category1List) {
            Long category1Id = baseCategory1.getId();
            String[] rankingDimensionArray = new String[]{
                    "hotScore",
                    "playStatNum",
                    "subscribeStatNum",
                    "buyStatNum",
                    "commentStatNum"
            };

            for (String rankingDimension : rankingDimensionArray) {
                //从ES中获取排行榜信息
                //根据条件和维度查询索引信息
                SearchResponse<AlbumInfoIndex> searchResponse = elasticsearchClient.search(
                        s -> s.index(INDEX_NAME)
                                .query(q -> q.term(t -> t.field("category1Id").value(category1Id)))
                                .sort(sort -> sort.field(f -> f.field(rankingDimension).order(SortOrder.Desc)))
                                .size(10),
                        AlbumInfoIndex.class);

                //获取数据
                List<Hit<AlbumInfoIndex>> hits = searchResponse.hits().hits();
                if (CollectionUtil.isNotEmpty(hits)) {
                    List<AlbumInfoIndex> list = hits.stream().map(hit -> hit.source()).collect(Collectors.toList());

                    //将排行榜信息存入redis
                    String key = RedisConstant.RANKING_KEY_PREFIX + category1Id;
                    redisTemplate.opsForHash().put(key, rankingDimension, list);
                }
            }
        }
    }

    @Override
    public List<AlbumInfoIndex> getRankingList(Long category1Id, String dimension) {

        String key = RedisConstant.RANKING_KEY_PREFIX + category1Id;
        Boolean hashKey = redisTemplate.opsForHash().hasKey(key, dimension);
        if (hashKey) {
            return (List) redisTemplate.opsForHash().get(key, dimension);
        }

        return null;
    }

    private List<String> parseSuggestResult(String mySuggestKeyword, SearchResponse<SuggestIndex> searchResponse) {

        ArrayList<String> list = new ArrayList<>();
        List<Suggestion<SuggestIndex>> suggestionList = searchResponse.suggest().get(mySuggestKeyword);
        for (Suggestion<SuggestIndex> suggestIndexSuggestion : suggestionList) {
            List<CompletionSuggestOption<SuggestIndex>> suggestOptionList = suggestIndexSuggestion.completion().options();
            for (CompletionSuggestOption<SuggestIndex> suggestIndexCompletionSuggestOption : suggestOptionList) {
                SuggestIndex suggestIndex = suggestIndexCompletionSuggestOption.source();
                String title = suggestIndex.getTitle();
                list.add(title);
            }
        }
        return list;
    }
}

