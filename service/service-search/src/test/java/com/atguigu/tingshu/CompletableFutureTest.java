package com.atguigu.tingshu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

@SpringBootTest(classes = ServiceSearchApplication.class)
public class CompletableFutureTest {

    @Autowired
    private ThreadPoolExecutor threadPoolExecutor;

    @Test
    public void test() throws ExecutionException, InterruptedException {
        //1.构建任务任务A对象-需要返回结果
        CompletableFuture<String> completableFutureA = CompletableFuture.supplyAsync(() -> {
            System.out.println(Thread.currentThread().getName() + ",任务A执行");
            return "resultA";
        }, threadPoolExecutor);

        //2.基于异步任务A构建异步任务B，B需要获取A任务执行结果，B不返回结果
        CompletableFuture<Void> completableFutureB = completableFutureA.thenAcceptAsync(resultA -> {
            System.out.println(Thread.currentThread().getName() + ",任务B执行,获取到A结果：" + resultA);
        }, threadPoolExecutor);

        //3.基于异步任务A构建异步任务C，C需要获取A任务执行结果，C不返回结果
        CompletableFuture<Void> completableFutureC = completableFutureA.thenAcceptAsync(resultA -> {
            System.out.println(Thread.currentThread().getName() + ",任务C执行,获取到A结果：" + resultA);
        }, threadPoolExecutor);

        //3.x 基于异步任务A构建异步任务D，D需要获取A任务执行结果，D返回结果
        CompletableFuture<String> completableFutureD = completableFutureA.thenApplyAsync(resultA -> {
            System.out.println(Thread.currentThread().getName() + ",任务D执行,获取到A结果：" + resultA);
            return "resultD";
        }, threadPoolExecutor);

        //4.组合所有异步任务 A,B,C,D任务全部执行完毕主线程继续
        CompletableFuture
                .allOf(completableFutureA, completableFutureB, completableFutureC, completableFutureD)
                .join();

        String d = completableFutureD.get();
        String a = completableFutureA.get();
        System.out.println(Thread.currentThread().getName()+",结束"+",A的结果："+a+",D的结果："+d);
    }


    public static void main(String[] args) {
        //1.构建任务任务A对象-需要返回结果
        CompletableFuture<String> completableFutureA = CompletableFuture.supplyAsync(() -> {
            System.out.println(Thread.currentThread().getName() + ",任务A执行");
            return "resultA";
        });

        //2.基于异步任务A构建异步任务B，B需要获取A任务执行结果，B不返回结果
        CompletableFuture<Void> completableFutureB = completableFutureA.thenAcceptAsync(resultA -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            System.out.println(Thread.currentThread().getName() + ",任务B执行,获取到A结果：" + resultA);
        });

        //3.基于异步任务A构建异步任务C，C需要获取A任务执行结果，C不返回结果
        CompletableFuture<Void> completableFutureC = completableFutureA.thenAcceptAsync(resultA -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            System.out.println(Thread.currentThread().getName() + ",任务C执行,获取到A结果：" + resultA);
        });

        //4.组合所有异步任务 A,B,C三个任务全部执行完毕主线程继续
        CompletableFuture
                .allOf(completableFutureA, completableFutureB, completableFutureC)
                .join();

        System.out.println(Thread.currentThread().getName()+",结束");
    }
}