package com.yaowutech.warehouse.common;

import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * MVC 异步执行器与统一请求期限，安全上下文跟随异步请求。
 * @author warehouse
 * @since 2026-12-11
 */
@Configuration
public class WebConfiguration {
    /** 唯一业务线程池，队列饱和直接拒绝而不阻塞请求线程。 */
    @Bean
    public ThreadPoolTaskExecutor applicationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(32);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("warehouse-worker-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }

    /** 所有控制器使用 Callable，超时统一交给错误出口。 */
    @Bean
    public WebMvcConfigurer requestTimeout(ThreadPoolTaskExecutor applicationTaskExecutor,
            @Value("${warehouse.timeout.default-seconds:60}") long seconds) {
        AsyncTaskExecutor secured = new DelegatingSecurityContextAsyncTaskExecutor(applicationTaskExecutor);
        return new WebMvcConfigurer() {
            @Override
            public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
                configurer.setTaskExecutor(secured).setDefaultTimeout(seconds * 1000L);
            }
        };
    }
}
