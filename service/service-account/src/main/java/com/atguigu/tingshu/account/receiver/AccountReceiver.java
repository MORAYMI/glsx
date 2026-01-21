package com.atguigu.tingshu.account.receiver;



import com.atguigu.tingshu.account.service.UserAccountService;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.rabbitmq.client.Channel;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class AccountReceiver {

    @Autowired
    private UserAccountService userAccountService;

    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 监听用户注册消息；初始化账户记录
     * 考虑问题：1、幂等性处理  2、事务管理
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = MqConst.QUEUE_USER_REGISTER, durable = "true"),
            exchange = @Exchange(value = MqConst.EXCHANGE_USER),
            key = MqConst.ROUTING_USER_REGISTER
    ))
    @SneakyThrows
    public void userRegister(Long userId, Message message, Channel channel) {

        long deliveryTag = message.getMessageProperties().getDeliveryTag();

        //幂等性处理
        String key = "user:register:" + userId;
        Boolean isFirst = redisTemplate.opsForValue().setIfAbsent(key, userId, 1, TimeUnit.MINUTES);
        if(!isFirst) {
            channel.basicAck(deliveryTag, false);
            return;
        }

        try {
            //判断
            userAccountService.saveUserAccount(userId);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
