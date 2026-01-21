package com.atguigu.tingshu.common.login;

import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.result.ResultCodeEnum;
import com.atguigu.tingshu.common.util.AuthContextHolder;
import com.atguigu.tingshu.vo.user.UserInfoVo;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Slf4j
@Aspect //声明切面类
@Component //将切面类对象注册到IOC容器
public class GuiGuLoginAspect {

    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 验证登录状态、获取用户ID通知逻辑
     *
     * 五种通知：前置、后置、异常、最终、环绕
     * 前置通知就行
     * 为了后面业务方便扩展 选择用环绕通知：应用场景 - 性能监控、事务管理、缓存处理
     *
     * @param joinPoint  切点方法对象
     * @param guiGuLogin 自定义登录注解
     * @return
     */
    @SneakyThrows //动态生成try catch(Throwable)
    @Around("execution(* com.atguigu.tingshu.*.api.*.*(..)) && @annotation(guiGuLogin)")
    public Object loginAspect(ProceedingJoinPoint joinPoint, GuiGuLogin guiGuLogin) {

        log.info("前置通知...");
        //1.获取小程序端（客户端）提交令牌Token
        //1.1 通过请求上下文对象RequestContextHolder获取请求属性对象 - 普通类中获取到请求对象
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        //1.2 将RequestAttributes（接口）转为ServletRequestAttributes（实现类）
        ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) requestAttributes;
        //1.3 获取请求对象
        HttpServletRequest request = servletRequestAttributes.getRequest();
        //HttpServletResponse response = servletRequestAttributes.getResponse();

        //1.4 基于请求对象获取请求头：token
        String token = request.getHeader("token");

        //2.查询存放在Redis中用户信息（何时存入：登录成功后）
        //2.1 构建用户登录信息key
        String loginKey = RedisConstant.USER_LOGIN_KEY_PREFIX + token;
        //2.2 查询存入Redis中用户信息
        UserInfoVo UserInfoVo = (UserInfoVo) redisTemplate.opsForValue().get(loginKey);

        //3.判断注解是否要求必须登录，如果要求登录且用户信息为空，抛出异常业务状态：208引导用户登录
        if (guiGuLogin.required() && UserInfoVo == null) {
            throw new GuiguException(ResultCodeEnum.LOGIN_AUTH);
        }

        //4.如果用户信息存在，将用户ID存入ThreadLocal
        if (UserInfoVo != null) {
            AuthContextHolder.setUserId(UserInfoVo.getId());
        }

        //执行目标方法
        Object resultObject = joinPoint.proceed();

        //5.将ThreaLocal中数据手动清理避免OOM出现
        AuthContextHolder.removeUserId();
        log.info("后置通知...");

        return resultObject;
    }
}
