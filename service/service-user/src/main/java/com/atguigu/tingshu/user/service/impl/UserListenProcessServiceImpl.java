package com.atguigu.tingshu.user.service.impl;

import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.common.constant.SystemConstant;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.atguigu.tingshu.common.rabbit.service.RabbitService;
import com.atguigu.tingshu.common.util.MongoUtil;
import com.atguigu.tingshu.model.user.UserListenProcess;
import com.atguigu.tingshu.user.service.UserListenProcessService;
import com.atguigu.tingshu.vo.album.TrackStatMqVo;
import com.atguigu.tingshu.vo.user.UserListenProcessVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@SuppressWarnings({"all"})
public class UserListenProcessServiceImpl implements UserListenProcessService {

	@Autowired
	private MongoTemplate mongoTemplate;

	/**
	 * 获取当前用户收听声音播放进度
	 *
	 * @param userId  用户ID
	 * @param trackId 声音ID
	 * @return
	 */
	@Override
	public BigDecimal getTrackBreakSecond(Long userId, Long trackId) {
		//1.构建查询条件
		Query query = new Query();
		query.addCriteria(Criteria.where("userId").is(userId).and("trackId").is(trackId));
		//2.执行查询播放进度
		UserListenProcess userListenProcess = mongoTemplate.findOne(query, UserListenProcess.class, MongoUtil.getCollectionName(MongoUtil.MongoCollectionEnum.USER_LISTEN_PROCESS, userId));
		if (userListenProcess != null) {
			return userListenProcess.getBreakSecond();
		}
		return new BigDecimal("0.00");
	}

	@Autowired
	private RedisTemplate redisTemplate;

	@Autowired
	private RabbitService rabbitService;

	/**
	 * 更新当前用户收听声音播放进度
	 *
	 * @param userId              用户ID
	 * @param userListenProcessVo 播放进度信息
	 * @return
	 */
	@Override
	public void updateListenProcess(Long userId, UserListenProcessVo userListenProcessVo) {

		Long albumId = userListenProcessVo.getAlbumId();
		Long trackId = userListenProcessVo.getTrackId();
		BigDecimal breakSecond = userListenProcessVo.getBreakSecond();

		Query query = new Query();
		Criteria criteria = Criteria
				.where("userId").is(userId)
				.and("trackId").is(trackId);
		query.addCriteria(criteria);
		query.limit(1); //如果前端请求积压，可能导致后端并发处理，数据就会有多条记录。只获取第一条

		String collectionName = MongoUtil.getCollectionName(MongoUtil.MongoCollectionEnum.USER_LISTEN_PROCESS, userId);
		UserListenProcess userListenProcess = mongoTemplate.findOne(
				query,
				UserListenProcess.class,
				collectionName);

		if(userListenProcess == null){
			//保存
			userListenProcess = new UserListenProcess();
			userListenProcess.setUserId(userId);
			userListenProcess.setAlbumId(albumId);
			userListenProcess.setTrackId(trackId);
			userListenProcess.setBreakSecond(breakSecond);
			userListenProcess.setCreateTime(new Date());
			userListenProcess.setUpdateTime(new Date());
			userListenProcess.setIsShow(1);
		}else{
			//更新
			userListenProcess.setBreakSecond(breakSecond);
			userListenProcess.setUpdateTime(new Date());
		}

		mongoTemplate.save(userListenProcess, collectionName);


		//统计播放量：一天一个用户一个音频统计一次播放量
		//将trackId存入redis，如果不存在，则发消息，如果存在则退出
		DateTime dateTime = DateUtil.endOfDay(new Date());
		long ttl = dateTime.getTime() - System.currentTimeMillis();
		String key = RedisConstant.USER_TRACK_REPEAT_STAT_PREFIX + userId + ":" + trackId;
		boolean flag = redisTemplate.opsForValue().setIfAbsent(key, trackId, ttl, TimeUnit.MICROSECONDS);

		if(flag){
			//发送MQ消息
			TrackStatMqVo trackStatMqVo = new TrackStatMqVo();
			trackStatMqVo.setStatType(SystemConstant.TRACK_STAT_PLAY);//0701播放量
			trackStatMqVo.setTrackId(trackId);
			trackStatMqVo.setAlbumId(albumId);
			trackStatMqVo.setBusinessNo(IdUtil.fastSimpleUUID());
			trackStatMqVo.setCount(1);

			rabbitService.sendMessage(
					MqConst.EXCHANGE_TRACK,
					MqConst.ROUTING_TRACK_STAT_UPDATE,
					JSONObject.toJSONString(trackStatMqVo)
			);
		}
	}

	/**
	 * 获取用户最近一次播放记录
	 *
	 * @param userId
	 * @return
	 */
	@Override
	public Map<String, Long> getLatelyTrack(Long userId) {
		//根据用户ID查询播放进度集合，按照更新时间倒序，获取第一条记录
		//1.构建查询条件对象
		Query query = new Query();
		//1.1 封装用户ID查询条件
		query.addCriteria(Criteria.where("userId").is(userId));
		//1.2 按照更新时间排序
		query.with(Sort.by(Sort.Direction.DESC, "updateTime"));
		//1.3 只获取第一条记录
		query.limit(1);
		//2.执行查询
		UserListenProcess listenProcess = mongoTemplate.findOne(query, UserListenProcess.class, MongoUtil.getCollectionName(MongoUtil.MongoCollectionEnum.USER_LISTEN_PROCESS, userId));
		if (listenProcess != null) {
			//封装响应结果
			Map<String, Long> mapResult = new HashMap<>();
			mapResult.put("albumId", listenProcess.getAlbumId());
			mapResult.put("trackId", listenProcess.getTrackId());
			return mapResult;
		}
		return null;
	}
}
