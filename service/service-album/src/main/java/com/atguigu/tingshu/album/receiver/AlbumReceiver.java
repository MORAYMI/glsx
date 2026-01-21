package com.atguigu.tingshu.album.receiver;

import com.alibaba.fastjson.JSON;
import com.atguigu.tingshu.album.service.TrackInfoService;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.atguigu.tingshu.common.util.ExceptionUtil;
import com.atguigu.tingshu.vo.album.TrackStatMqVo;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
public class AlbumReceiver {

    @Autowired
    private TrackInfoService trackInfoService;

    /**
     * 更新声音统计
     *
     * @param value
     * @param message
     * @param channel
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = MqConst.QUEUE_TRACK_STAT_UPDATE, durable = "true", autoDelete = "false"),
            exchange = @Exchange(value = MqConst.EXCHANGE_TRACK),
            key = {MqConst.ROUTING_TRACK_STAT_UPDATE}
    ))
    public void updateTrackStat(String value, Message message, Channel channel){



        MessageProperties messageProperties = message.getMessageProperties();
        long deliveryTag = messageProperties.getDeliveryTag();

        try {
            if(StringUtils.isNotBlank(value)){

                TrackStatMqVo trackStatMqVo = JSON.parseObject(value, TrackStatMqVo.class);

                trackInfoService.updateTrackStat(trackStatMqVo);
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {

            try {
                channel.basicNack(deliveryTag, false, true);
            } catch (Exception ex) {
                log.error(ExceptionUtil.getErrorMessage(e));
                //throw new GuiguException()
            }
        }
    }
}
