package eu.eudi.verifier.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Async executor configuration.
 *
 * <p>Provides a dedicated thread pool for Stripe API calls so that billing I/O
 * never contends with the main Tomcat worker threads.
 */
@Configuration
public class AsyncConfig {

    @Bean(name = "stripeTaskExecutor")
    public Executor stripeTaskExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("stripe-");
        executor.setWaitForTasksToCompleteOnShutdown(false);
        executor.initialize();
        return executor;
    }
}
