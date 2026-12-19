package com.stylepulse.start;

import com.stylepulse.client.metric.SalesEventAppService;
import com.stylepulse.client.metric.req.AcceptSalesEventRequestDTO;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Configuration
@Profile("demo")
public class DemoConfiguration {
    /** 演示 H2 每次重建，配套键也按本次运行隔离。 */
    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory factory) {
        String prefix = "sp:demo:" + UUID.randomUUID() + ":";
        var template = new StringRedisTemplate(factory);
        template.setKeySerializer(new RedisSerializer<String>() {
            public byte[] serialize(String key) {
                return (prefix + key).getBytes(StandardCharsets.UTF_8);
            }
            public String deserialize(byte[] raw) {
                return new String(raw, StandardCharsets.UTF_8).substring(prefix.length());
            }
        });
        return template;
    }

    @Bean
    public ApplicationRunner seedSales(SalesEventAppService sales) {
        return args -> {
            long now = System.currentTimeMillis();
            int[][] daily = {{66, 108, 81, 145, 120, 186, 244}, {0, 0, 0, 0, 0, 12, 14}, {8, 6, 9, 5, 2, 1, 1}};
            for (int s = 0; s < daily.length; s++) {
                for (int day = 0; day < 7; day++) {
                    int remaining = daily[s][day];
                    for (int k = 0; k < 6 && remaining > 0; k++) {
                        int qty = k == 5 ? remaining : daily[s][day] * new int[]{9, 17, 12, 25, 16}[k] / 100;
                        if (qty == 0) continue;
                        remaining -= qty;
                        var event = new AcceptSalesEventRequestDTO();
                        event.setEventId("demo-" + s + "-" + day + "-" + k);
                        event.setStyleId(s + 1L);
                        event.setQty(qty);
                        event.setEventTimeMillis(now - ((6 - day) * 24L + 22 - k * 4L) * 3600000);
                        var result = sales.acceptSalesEvent(event);
                        if (!result.isSuccess() || !result.getData().isAccepted()) {
                            throw new IllegalStateException("演示销量初始化失败，请检查 Redis");
                        }
                    }
                }
            }
        };
    }
}
