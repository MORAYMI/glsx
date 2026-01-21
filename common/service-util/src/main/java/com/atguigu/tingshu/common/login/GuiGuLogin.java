package com.atguigu.tingshu.common.login;

import java.lang.annotation.*;

/**
 * 自定义注解：该注解被使用到web层controller方法上，用于验证用户认证状态
 */
// 元注解，指定该注解可以用于方法上
@Target({ElementType.METHOD})
// 元注解，指定注解在运行时保留，可以通过反射获取
@Retention(RetentionPolicy.RUNTIME)
// 元注解，表示该注解可以被继承
@Documented
public @interface GuiGuLogin {

    /**
     * 是否必须登录，默认为：必须登录
     * @return true表示必须登录，false表示非必须登录
     */
    boolean required() default true;

}
