package com.atguigu.tingshu.order.service;

import com.atguigu.tingshu.model.order.OrderInfo;
import com.atguigu.tingshu.vo.order.OrderInfoVo;
import com.atguigu.tingshu.vo.order.TradeVo;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.Map;

public interface OrderInfoService extends IService<OrderInfo> {

    /**
     * 处理订单结算页面数据汇总（VIP会员、专辑、声音）
     * @param userId 用户ID
     * @param tradeVo 选择下单购买项目信息
     * @return
     *//**
     //     * 订单结算页面渲染-数据汇总
     //     *
     //     * @return
     //     */
//    OrderInfoVo trade(Long userId, TradeVo tradeVo);
    OrderInfoVo tradeOrderData(Long userId, TradeVo tradeVo);

//

    /**
     * 提交订单，处理余额付款情况
     * @param orderInfoVo 订单VO信息
     * @param userId 用户ID
     * @return
     */
    Map<String, String> submitOrder(OrderInfoVo orderInfoVo, Long userId);

    /**
     * 保存订单及订单商品明细优惠明细
     * @param orderInfoVo 订单信息VO对象
     * @param userId 用户ID
     * @return 保存后订单对象
     */
    OrderInfo saveOrderInfo(OrderInfoVo orderInfoVo, Long userId);

    /**
     * 获取订单信息
     *
     * @param orderNo
     * @return
     */
    OrderInfo getOrderInfo(String orderNo);

    /**
     * 分页获取当前用户订单列表
     * @param pageInfo
     * @param userId
     * @return
     */
    Page<OrderInfo> getUserOrderByPage(Page<OrderInfo> pageInfo, Long userId);

    /**
     * 取消订单
     * @param orderId
     */
    void orderCancel(Long orderId);

    /**
     * 用户支付成功后，修改订单状态
     * @param orderNo 订单编号
     */
    void orderPaySuccess(String orderNo);
}
