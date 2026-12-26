package com.krikbuzz.config;

import com.krikbuzz.simulator.OutcomeGenerator;
import com.krikbuzz.websocket.BallHub;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class AppConfig {

    @Bean Clock clock() { return Clock.systemUTC(); }

    @Bean BallHub ballHub() { return new BallHub(); }

    @Bean OutcomeGenerator outcomeGenerator() { return new OutcomeGenerator(new SecureRandom()); }

    @Bean(destroyMethod = "shutdown") ExecutorService socketExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /** Small and bounded: when Gemini is slow, work is rejected and the rule-based text is used. */
    @Bean ThreadPoolTaskExecutor aiExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("ai-");
        return executor;
    }
}
