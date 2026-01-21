package com.atguigu.tingshu.order.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.IdUtil;
import com.atguigu.tingshu.account.AccountFeignClient;
import com.atguigu.tingshu.album.AlbumFeignClient;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.common.constant.SystemConstant;
import com.atguigu.tingshu.common.delay.DelayMsgService;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.result.ResultCodeEnum;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.model.album.TrackInfo;
import com.atguigu.tingshu.model.order.OrderDerate;
import com.atguigu.tingshu.model.order.OrderDetail;
import com.atguigu.tingshu.model.order.OrderInfo;
import com.atguigu.tingshu.model.user.VipServiceConfig;
import com.atguigu.tingshu.order.helper.SignHelper;
import com.atguigu.tingshu.order.mapper.OrderDerateMapper;
import com.atguigu.tingshu.order.mapper.OrderDetailMapper;
import com.atguigu.tingshu.order.mapper.OrderInfoMapper;
import com.atguigu.tingshu.order.service.OrderInfoService;
import com.atguigu.tingshu.user.client.UserFeignClient;
import com.atguigu.tingshu.vo.account.AccountDeductVo;
import com.atguigu.tingshu.vo.order.OrderDerateVo;
import com.atguigu.tingshu.vo.order.OrderDetailVo;
import com.atguigu.tingshu.vo.order.OrderInfoVo;
import com.atguigu.tingshu.vo.order.TradeVo;
import com.atguigu.tingshu.vo.user.UserInfoVo;
import com.atguigu.tingshu.vo.user.UserPaidRecordVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@SuppressWarnings({"all"})
public class OrderInfoServiceImpl extends ServiceImpl<OrderInfoMapper, OrderInfo> implements OrderInfoService {

    @Autowired
    private OrderInfoMapper orderInfoMapper;

    @Autowired
    private UserFeignClient userFeignClient;

    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    AlbumFeignClient albumFeignClient;

    /**
     * 处理订单结算页面数据汇总（VIP会员、专辑、声音）
     *
     * @param userId  用户ID
     * @param tradeVo 选择下单购买项目信息
     * @return
     */
    @Override
    public OrderInfoVo tradeOrderData(Long userId, TradeVo tradeVo) {

        String itemType = tradeVo.getItemType();//购买方式
        Long itemId = tradeVo.getItemId();

        OrderInfoVo orderInfoVo = new OrderInfoVo();
        orderInfoVo.setItemType(itemType);//购买方式

        BigDecimal orderAmount =  new BigDecimal("0.00");
        BigDecimal derateAmount =  new BigDecimal("0.00");
        BigDecimal originalAmount = new BigDecimal("0.00");

        List<OrderDetailVo> orderDetailVoList = new ArrayList<>();
        List<OrderDerateVo> orderDerateVoList = new ArrayList<>();

        if(SystemConstant.ORDER_ITEM_TYPE_VIP.equals(itemType)){
            //VIP购买
            //获取VIP购买信息的详情
            VipServiceConfig vipServiceConfig = userFeignClient.getVipServiceConfig(itemId).getData();
            Assert.notNull(vipServiceConfig, "VIP套餐不存在，{}", itemId);

            orderAmount = vipServiceConfig.getDiscountPrice();//折后价格
            originalAmount = vipServiceConfig.getPrice();//展示价格
            derateAmount = originalAmount.subtract(orderAmount); //折扣价

            //价格信息
            OrderDetailVo orderDetailVo = new OrderDetailVo();
            orderDetailVo.setItemId(itemId);
            orderDetailVo.setItemName(vipServiceConfig.getName());
            orderDetailVo.setItemPrice(vipServiceConfig.getPrice());
            orderDetailVo.setItemUrl(vipServiceConfig.getImageUrl());
            orderDetailVoList.add(orderDetailVo);

            //折扣信息
            OrderDerateVo orderDerateVo = new OrderDerateVo();
            orderDerateVo.setDerateType(SystemConstant.ORDER_DERATE_VIP_SERVICE_DISCOUNT);
            orderDerateVo.setDerateAmount(derateAmount);
            orderDerateVo.setRemarks("VIP限时优惠：" + derateAmount);
            orderDerateVoList.add(orderDerateVo);

        }else if(SystemConstant.ORDER_ITEM_TYPE_ALBUM.equals(itemType)){
            //判断当前用户是否已经购买该专辑
            Boolean paidAlbum = userFeignClient.isPaidAlbum(itemId).getData();
            if(paidAlbum){
                throw new GuiguException(ResultCodeEnum.REPEAT_BUY_ERROR);
            }

            //获取用户身份信息
            UserInfoVo userInfoVo = userFeignClient.getUserInfoVoById(userId).getData();
            Assert.notNull(userInfoVo, "用户信息为空");
            Integer isVip = userInfoVo.getIsVip();

            //获取专辑信息
            AlbumInfo albumInfo = albumFeignClient.getAlbumInfoInner(itemId).getData();
            Assert.notNull(albumInfo, "专辑信息为空");

            //获取专辑价格信息
            BigDecimal price = albumInfo.getPrice();

            originalAmount = price; //订单金额
            orderAmount = price; //如果专辑中没有任何折扣信息，则订单价格就是原始价格

            //普通用户折扣
            BigDecimal discount = albumInfo.getDiscount();
            if(discount.intValue() != -1){//有普通用户折扣
                //非vip
                if(isVip.intValue() == 0){
                    orderAmount = originalAmount.multiply(discount).divide(new BigDecimal("10"), 2, RoundingMode.HALF_UP);
                }

                //vip 过期
                if(isVip.intValue() == 1 && new Date().after(userInfoVo.getVipExpireTime())){
                    orderAmount = originalAmount.multiply(discount).divide(new BigDecimal("10"), 2, RoundingMode.HALF_UP);
                }
            }

            //VIP折扣
            BigDecimal vipDiscount = albumInfo.getVipDiscount();
            if(vipDiscount.intValue() != -1){//有VIP折扣
                //是vip且没有过期
                if(isVip.intValue() == 1 && new Date().before(userInfoVo.getVipExpireTime())){
                    orderAmount = originalAmount.multiply(vipDiscount).divide(new BigDecimal("10"), 2, RoundingMode.HALF_UP);
                }
            }

            derateAmount = originalAmount.subtract(orderAmount);

            //价格信息
            OrderDetailVo orderDetailVo = new OrderDetailVo();
            orderDetailVo.setItemId(itemId);
            orderDetailVo.setItemName(albumInfo.getAlbumTitle());
            orderDetailVo.setItemPrice(originalAmount);
            orderDetailVo.setItemUrl(albumInfo.getCoverUrl());
            orderDetailVoList.add(orderDetailVo);

            //折扣信息
            if(derateAmount.doubleValue() > 0){
                OrderDerateVo orderDerateVo = new OrderDerateVo();
                orderDerateVo.setDerateType(SystemConstant.ORDER_DERATE_ALBUM_DISCOUNT);
                orderDerateVo.setDerateAmount(derateAmount);
                orderDerateVo.setRemarks("专辑优惠：" + derateAmount);
                orderDerateVoList.add(orderDerateVo);
            }

        }else if(SystemConstant.ORDER_ITEM_TYPE_TRACK.equals(itemType)){

            //声音购买
            List<TrackInfo> waitBuyTrackInfoList = albumFeignClient.getWaitBuyTrackInfoList(itemId, tradeVo.getTrackCount()).getData();
            if(CollectionUtil.isEmpty(waitBuyTrackInfoList)){
                throw new GuiguException(201, "没有要查找的声音");
            }

            //获取专辑信息
            AlbumInfo albumInfo = albumFeignClient.getAlbumInfoInner(waitBuyTrackInfoList.get(0).getAlbumId()).getData();
            Assert.notNull(albumInfo, "专辑信息为空");

            //获取声音的价格
            BigDecimal price = albumInfo.getPrice();

            //计算价格（没有折扣）
            originalAmount = price.multiply(new BigDecimal(waitBuyTrackInfoList.size()));
            orderAmount = originalAmount;


            /*for (TrackInfo trackInfo : waitBuyTrackInfoList) {
                //价格信息
                OrderDetailVo orderDetailVo = new OrderDetailVo();
                orderDetailVo.setItemId(trackInfo.getId());
                orderDetailVo.setItemName(trackInfo.getTrackTitle());
                orderDetailVo.setItemPrice(price);
                orderDetailVo.setItemUrl(trackInfo.getCoverUrl());
                orderDetailVoList.add(orderDetailVo);
            }*/
            orderDetailVoList= waitBuyTrackInfoList.stream()
                    .map(trackInfo -> {
                        OrderDetailVo orderDetailVo = new OrderDetailVo();
                        orderDetailVo.setItemId(trackInfo.getId());
                        orderDetailVo.setItemName(trackInfo.getTrackTitle());
                        orderDetailVo.setItemUrl(trackInfo.getCoverUrl());
                        orderDetailVo.setItemPrice(price);
                        return orderDetailVo;
                    }).collect(Collectors.toList());
        }

        orderInfoVo.setOrderAmount(orderAmount);
        orderInfoVo.setDerateAmount(derateAmount);
        orderInfoVo.setOriginalAmount(originalAmount);
        orderInfoVo.setOrderDetailVoList(orderDetailVoList);
        orderInfoVo.setOrderDerateVoList(orderDerateVoList);

        String tradeNo = IdUtil.fastSimpleUUID();
        orderInfoVo.setTradeNo(tradeNo);

        //业务实现：防止订单重复提交
        String tradeNoKey = RedisConstant.ORDER_TRADE_NO_PREFIX + userId;
        redisTemplate.opsForValue().set(tradeNoKey, tradeNo, 5, TimeUnit.MINUTES);

        //业务实现：签名
        orderInfoVo.setTimestamp(DateUtil.current());

        //将实体类转换成Map
        Map<String, Object> paramMap = BeanUtil.beanToMap(orderInfoVo, false, true);
        String sign = SignHelper.getSign(paramMap);

        orderInfoVo.setSign(sign);

        return orderInfoVo;
    }

    @Autowired
    private AccountFeignClient accountFeignClient;

    @Autowired
    private DelayMsgService delayMsgService;

    /**
     * 提交订单，处理余额付款情况
     *
     * @param orderInfoVo 订单VO信息
     * @param userId      用户ID
     * @return
     */
    @Override
    @GlobalTransactional(rollbackFor = Exception.class)
    public Map<String, String> submitOrder(OrderInfoVo orderInfoVo, Long userId) {
        //1.业务校验-验证流水号-解决订单重复提交问题
        String tradeNoKey = RedisConstant.ORDER_TRADE_NO_PREFIX + userId;
        //1.1 构建验证流水号lua脚本
        String scriptText = """
                if(redis.call('get', KEYS[1]) == ARGV[1])
                then
                  return redis.call('del', KEYS[1])
                else
                  return 0
                end
                """;

        //2.2 执行脚本，如果脚本返回结果为false 抛出异常即可
        DefaultRedisScript<Boolean> redisScript = new DefaultRedisScript<>(scriptText, Boolean.class);
        Boolean flag = (Boolean) redisTemplate.execute(
                redisScript,
                Arrays.asList(tradeNoKey),
                orderInfoVo.getTradeNo()
        );
        if (!flag) {
            throw new GuiguException(201, "请勿重复提交订单");
        }
        //2.验证签名-解决用户篡改订单中数据
        //2.1 将提交订单VO参数转为Map 加签并未加入"payWay" ,手动将提交参数Map中payWay移除掉
        Map<String, Object> mapParams = BeanUtil.beanToMap(orderInfoVo);
        mapParams.remove("payWay");
        //2.2 调用签名工具类进行验签
        SignHelper.checkSign(mapParams);
        System.out.println("验签成功！！！");
        //3.保存订单及订单明细、优惠明细
        OrderInfo orderInfo = this.saveOrderInfo(orderInfoVo, userId);
        //4.处理余额付款 支付方式：1103 余额支付
        if (SystemConstant.ORDER_PAY_ACCOUNT.equals(orderInfoVo.getPayWay())) {
            // 4.1 余额支付-远程调用账户服务扣减账户余额
            AccountDeductVo accountDeductVo = new AccountDeductVo();
            accountDeductVo.setOrderNo(orderInfo.getOrderNo());
            accountDeductVo.setUserId(userId);
            accountDeductVo.setAmount(orderInfo.getOrderAmount());
            accountDeductVo.setContent(orderInfo.getOrderTitle());
            Result deductResult = accountFeignClient.checkAndDeduct(accountDeductVo);
            if (ResultCodeEnum.SUCCESS.getCode().intValue() !=  deductResult.getCode().intValue()) {
                //扣减余额失败：全局事务都需要回滚
                throw new GuiguException(ResultCodeEnum.ACCOUNT_LESS);
            }
            // 4.2 虚拟物品发货-远程调用用户服务新增购买记录
            UserPaidRecordVo userPaidRecordVo = new UserPaidRecordVo();
            userPaidRecordVo.setOrderNo(orderInfo.getOrderNo());
            userPaidRecordVo.setUserId(userId);
            userPaidRecordVo.setItemType(orderInfo.getItemType());
            //List<OrderDetail> orderDetailList = orderInfo.getOrderDetailList();
            //List<Long> itemIdList = orderDetailList.stream().map(OrderDetail::getItemId).collect(Collectors.toList());
            List<OrderDetailVo> orderDetailVoList = orderInfoVo.getOrderDetailVoList();
            List<Long> itemIdList = orderDetailVoList.stream().map(OrderDetailVo::getItemId).collect(Collectors.toList());

            userPaidRecordVo.setItemIdList(itemIdList);
            Result paidRecordResult = userFeignClient.savePaidRecord(userPaidRecordVo);
            if(ResultCodeEnum.SUCCESS.getCode().intValue() !=  paidRecordResult.getCode().intValue()){
                //扣减余额失败，全局事务回滚
                throw new GuiguException(201, "新增购买记录异常");
            }
            // 4.3 订单状态：已支付
            orderInfo.setOrderStatus(SystemConstant.ORDER_STATUS_PAID);
            orderInfoMapper.updateById(orderInfo);
        }
        // MQ发延迟消息, 延迟关单是 “兜底机制”, 而非 “失败补偿”, 订单持久化成功后立即发送
        //发送延迟消息
        delayMsgService.sendDelayMessage(
                MqConst.QUEUE_ORDER_CANCEL,
                orderInfo.getId().toString(),
                MqConst.CANCEL_ORDER_DELAY_TIME
        );
        //5.响应提交成功订单编号
        Map<String, String> mapResult = new HashMap<>();
        mapResult.put("orderNo", orderInfo.getOrderNo());
        return mapResult;
    }

    @Autowired
    private OrderDetailMapper orderDetailMapper;

    @Autowired
    private OrderDerateMapper orderDerateMapper;

    /**
     * 保存订单及订单商品明细优惠明细
     *
     * @param orderInfoVo 订单信息VO对象
     * @param userId      用户ID
     * @return 保存后订单对象
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderInfo saveOrderInfo(OrderInfoVo orderInfoVo, Long userId) {
        //1.保存订单
        //1.1 通过拷贝将订单VO中信息拷贝到订单PO对象中
        OrderInfo orderInfo = BeanUtil.copyProperties(orderInfoVo, OrderInfo.class);
        //1.2 设置用户ID
        orderInfo.setUserId(userId);
        //1.3 为订单设置初始付款状态：未支付
        orderInfo.setOrderStatus(SystemConstant.ORDER_STATUS_UNPAID);
        //1.4 生成全局唯一订单编号 形式：当日日期+雪花算法
        String orderNo = DateUtil.today().replaceAll("-", "") + IdUtil.getSnowflakeNextId();
        orderInfo.setOrderNo(orderNo);
        //1.5 保存订单
        orderInfoMapper.insert(orderInfo);
        Long orderId = orderInfo.getId();

        //2.保存订单商品明细
        List<OrderDetailVo> orderDetailVoList = orderInfoVo.getOrderDetailVoList();
        if (CollectionUtil.isNotEmpty(orderDetailVoList)) {
            orderDetailVoList.forEach(orderDetailVo -> {
                OrderDetail orderDetail = BeanUtil.copyProperties(orderDetailVo, OrderDetail.class);
                //关联订单ID
                orderDetail.setOrderId(orderId);
                orderDetailMapper.insert(orderDetail);
            });
        }

        //3.保存订单优惠明细
        List<OrderDerateVo> orderDerateVoList = orderInfoVo.getOrderDerateVoList();
        if (CollectionUtil.isNotEmpty(orderDerateVoList)) {
            orderDerateVoList.forEach(orderDetailVo -> {
                OrderDerate orderDerate = BeanUtil.copyProperties(orderDetailVo, OrderDerate.class);
                //关联订单ID
                orderDerate.setOrderId(orderId);
                orderDerateMapper.insert(orderDerate);
            });
        }
        //4.返回订单对象
        return orderInfo;
    }

    /**
     * 根据订单编号查询订单详情(订单商品明细、订单优惠明细)
     *
     * @param orderNo
     * @return
     */
    @Override
    public OrderInfo getOrderInfo(String orderNo) {
        //1.根据订单编号查询订单信息
        LambdaQueryWrapper<OrderInfo> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(OrderInfo::getOrderNo, orderNo);
        OrderInfo orderInfo = orderInfoMapper.selectOne(queryWrapper);
        if(orderInfo!=null){
            //2.跟订单ID查询订单明细列表
            LambdaQueryWrapper<OrderDetail> orderDetailLambdaQueryWrapper = new LambdaQueryWrapper<>();
            orderDetailLambdaQueryWrapper.eq(OrderDetail::getOrderId, orderInfo.getId());
            List<OrderDetail> orderDetailList = orderDetailMapper.selectList(orderDetailLambdaQueryWrapper);
            orderInfo.setOrderDetailList(orderDetailList);

            //3.跟订单ID查询订单优惠列表
            LambdaQueryWrapper<OrderDerate> orderDerateLambdaQueryWrapper = new LambdaQueryWrapper<>();
            orderDerateLambdaQueryWrapper.eq(OrderDerate::getOrderId, orderInfo.getId());
            List<OrderDerate> orderDerateList = orderDerateMapper.selectList(orderDerateLambdaQueryWrapper);
            orderInfo.setOrderDerateList(orderDerateList);

            //4.设置订单支付状态及支付方式：中文
            orderInfo.setOrderStatusName(this.getOrderStatusName(orderInfo.getOrderStatus()));
            orderInfo.setPayWayName(this.getPayWayName(orderInfo.getPayWay()));
            return orderInfo;
        }
        return null;
    }

    private String getOrderStatusName(String orderStatus) {
        if (SystemConstant.ORDER_STATUS_UNPAID.equals(orderStatus)) {
            return "未支付";
        } else if (SystemConstant.ORDER_STATUS_PAID.equals(orderStatus)) {
            return "已支付";
        } else if (SystemConstant.ORDER_STATUS_CANCEL.equals(orderStatus)) {
            return "取消";
        }
        return null;
    }

    /**
     * 根据支付方式编号得到支付名称
     *
     * @param payWay
     * @return
     */
    private String getPayWayName(String payWay) {
        if (SystemConstant.ORDER_PAY_WAY_WEIXIN.equals(payWay)) {
            return "微信";
        } else if (SystemConstant.ORDER_PAY_ACCOUNT.equals(payWay)) {
            return "余额";
        } else if (SystemConstant.ORDER_PAY_WAY_ALIPAY.equals(payWay)) {
            return "支付宝";
        }
        return "";
    }

    /**
     * 分页获取当前用户订单列表
     *
     * @param pageInfo
     * @param userId
     * @return
     */
    @Override
    public Page<OrderInfo> getUserOrderByPage(Page<OrderInfo> pageInfo, Long userId) {
        //1.调用持久层获取订单分页列表
        pageInfo = orderInfoMapper.getUserOrderByPage1(pageInfo, userId);
        //2.遍历处理订单状态、订单付费方式中文
        pageInfo.getRecords().forEach(orderInfo -> {
            orderInfo.setOrderStatusName(getOrderStatusName(orderInfo.getOrderStatus()));
            orderInfo.setPayWayName(getPayWayName(orderInfo.getPayWay()));
        });
        return pageInfo;
    }

    /**
     * 查询订单支付状态，完成订单关闭
     *
     * @param valueOf
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void orderCancel(Long valueOf) {
        //1.根据订单ID查询订单状态
        OrderInfo orderInfo = orderInfoMapper.selectById(valueOf);
        if (orderInfo != null && SystemConstant.ORDER_STATUS_UNPAID.equals(orderInfo.getOrderStatus())) {
            //2.如果订单为未支付，说明超时未付款-修改为关闭
            orderInfo.setOrderStatus(SystemConstant.ORDER_STATUS_CANCEL);
            orderInfoMapper.updateById(orderInfo);
        }
    }

    /**
     * 用户支付成功后，修改订单状态(远程调用用户服务-新增用户购买记录)
     *
     * @param orderNo 订单编号
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void orderPaySuccess(String orderNo) {
        //1.根据订单编号查询订单记录 判断订单状态
        OrderInfo orderInfo = this.getOrderInfo(orderNo);
        if (orderInfo != null && SystemConstant.ORDER_STATUS_PAID.equals(orderInfo.getOrderStatus())) {
            return;
        }
        //2.修改订单支付状态：已支付
        orderInfo.setOrderStatus(SystemConstant.ORDER_STATUS_PAID);
        orderInfoMapper.updateById(orderInfo);

        //3.远程调用“用户服务”新增用户购买记录（VIP，专辑）
        //3.1 构建用户购买记录VO对象
        UserPaidRecordVo userPaidRecordVo = new UserPaidRecordVo();
        userPaidRecordVo.setOrderNo(orderInfo.getOrderNo());
        userPaidRecordVo.setUserId(orderInfo.getUserId());
        userPaidRecordVo.setItemType(orderInfo.getItemType());
        //遍历订单中订单商品明细封装购买项目ID
        List<Long> itemIdList = orderInfo.getOrderDetailList().stream()
                .map(OrderDetail::getItemId)
                .collect(Collectors.toList());
        userPaidRecordVo.setItemIdList(itemIdList);

        //3.2 远程调用为用户新增购买记录
        Result userResult = userFeignClient.savePaidRecord(userPaidRecordVo);
        if (200 != userResult.getCode()) {
            throw new GuiguException(500, "新增购买记录异常！");
        }
    }
}
