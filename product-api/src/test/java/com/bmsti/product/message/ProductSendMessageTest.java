package com.bmsti.product.message;

import com.bmsti.product.dto.ProductDTO;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ProductSendMessageTest {

    @Test
    void sendsProductToConfiguredExchangeAndRoutingKey() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        ProductSendMessage productSendMessage = new ProductSendMessage(rabbitTemplate);
        productSendMessage.exchange = "exchange";
        productSendMessage.routingKey = "routing-key";
        ProductDTO product = new ProductDTO(1L, "Pen", 10, 2.5);

        productSendMessage.sendMessage(product);

        verify(rabbitTemplate).convertAndSend("exchange", "routing-key", product);
    }

}
