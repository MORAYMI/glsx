package com.atguigu.tingshu.search.receiver;


import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.atguigu.tingshu.common.result.ResultCodeEnum;
import com.atguigu.tingshu.search.service.SearchService;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import net.bytebuddy.implementation.bytecode.Throw;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
public class SearchReceiver {

    @Autowired
    private SearchService searchService;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = MqConst.QUEUE_ALBUM_UPPER, durable = "true"),
            exchange = @Exchange(value = MqConst.EXCHANGE_ALBUM),
            key = {MqConst.ROUTING_ALBUM_UPPER}
    ))
    public void albumUpper(Long albumId, Message message, Channel channel){

        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {

            //不需要做幂等性处理
            if(albumId!=null){
                searchService.upperAlbum(albumId);
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.out.println("重新入队");
            try {
                channel.basicNack(deliveryTag, false, true);
            } catch (IOException ex) {
                throw new GuiguException(ResultCodeEnum.SERVICE_ERROR);
            }
        }
    }

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = MqConst.QUEUE_ALBUM_LOWER, durable = "true"),
            exchange = @Exchange(value = MqConst.EXCHANGE_ALBUM),
            key = {MqConst.ROUTING_ALBUM_LOWER}
    ))
    public void albumLower(Long albumId, Message message, Channel channel){

        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {

            //不需要做幂等性处理
            if(albumId!=null){
                searchService.lowerAlbum(albumId);
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.out.println("重新入队");
            try {
                channel.basicNack(deliveryTag, false, true);
            } catch (IOException ex) {
                throw new GuiguException(ResultCodeEnum.SERVICE_ERROR);
            }
        }
    }
}
