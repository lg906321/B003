package com.example.file.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String FILE_PROCESS_EXCHANGE = "file.process.exchange";
    public static final String VIDEO_TRANSCODE_QUEUE = "video.transcode.queue";
    public static final String THUMBNAIL_QUEUE = "thumbnail.queue";
    public static final String VIDEO_TRANSCODE_ROUTING_KEY = "video.transcode";
    public static final String THUMBNAIL_ROUTING_KEY = "thumbnail.generate";

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(messageConverter());
        return rabbitTemplate;
    }

    @Bean
    public TopicExchange fileProcessExchange() {
        return new TopicExchange(FILE_PROCESS_EXCHANGE, true, false);
    }

    @Bean
    public Queue videoTranscodeQueue() {
        return QueueBuilder.durable(VIDEO_TRANSCODE_QUEUE)
                .deadLetterExchange(FILE_PROCESS_EXCHANGE + ".dlx")
                .deadLetterRoutingKey("dead.letter")
                .build();
    }

    @Bean
    public Queue thumbnailQueue() {
        return QueueBuilder.durable(THUMBNAIL_QUEUE)
                .deadLetterExchange(FILE_PROCESS_EXCHANGE + ".dlx")
                .deadLetterRoutingKey("dead.letter")
                .build();
    }

    @Bean
    public Binding videoTranscodeBinding() {
        return BindingBuilder.bind(videoTranscodeQueue())
                .to(fileProcessExchange())
                .with(VIDEO_TRANSCODE_ROUTING_KEY);
    }

    @Bean
    public Binding thumbnailBinding() {
        return BindingBuilder.bind(thumbnailQueue())
                .to(fileProcessExchange())
                .with(THUMBNAIL_ROUTING_KEY);
    }
}
