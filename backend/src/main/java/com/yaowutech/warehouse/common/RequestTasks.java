package com.yaowutech.warehouse.common;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.async.WebAsyncTask;

/**
 * 为每个接口绑定统一的 60 秒请求期限，排队耗时也计入。
 * @author warehouse
 * @since 2026-12-11
 */
@Component
public class RequestTasks {
    private final long seconds;

    public RequestTasks(@Value("${warehouse.timeout.default-seconds:60}") long seconds) {
        this.seconds = seconds;
    }

    /** 创建带截止时间的异步请求；超时后 Spring 取消任务。 */
    public <T> WebAsyncTask<T> createRequestTask(Callable<T> work) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        return new WebAsyncTask<>(TimeUnit.SECONDS.toMillis(seconds), () -> {
            if (System.nanoTime() >= deadline) {
                throw ErrorEnum.REQUEST_TIMEOUT.exception();
            }
            return work.call();
        });
    }
}
