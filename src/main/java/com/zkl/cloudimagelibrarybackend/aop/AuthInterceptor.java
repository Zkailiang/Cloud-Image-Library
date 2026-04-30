package com.zkl.cloudimagelibrarybackend.aop;

import com.zkl.cloudimagelibrarybackend.annotation.AuthCheck;
import com.zkl.cloudimagelibrarybackend.exception.BusinessException;
import com.zkl.cloudimagelibrarybackend.exception.ErrorCode;
import com.zkl.cloudimagelibrarybackend.model.entity.User;
import com.zkl.cloudimagelibrarybackend.model.enums.UserRoleEnum;
import com.zkl.cloudimagelibrarybackend.service.UserService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

@Aspect
@Component
public class AuthInterceptor {

    // 注入用户服务，获取当前登录用户信息
    @Resource
    private UserService userService;

    /**
     * 执行拦截
     *
     * @param joinPoint 切点（被拦截的方法）
     * @param authCheck 自定义注解
     */
    @Around("@annotation(authCheck)")    // 环绕切面，在方法执行前后都能拦截，且只拦截加了@AuthCheck注解的接口
    public Object doInterceptor(ProceedingJoinPoint joinPoint, AuthCheck authCheck) throws Throwable {
        // 从注解中获取需要的权限角色
        String mustRole = authCheck.mustRole();
        // 通过上下文获取当前请求对象
        RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
        HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
        // 获取当前登录用户
        User loginUser = userService.getLoginUser(request);
        UserRoleEnum mustRoleEnum = UserRoleEnum.getEnumByValue(mustRole);
        // 如果不需要权限，放行
        if (mustRoleEnum == null) {
            return joinPoint.proceed();
        }
        // 以下代码：必须有权限，才会通过
        UserRoleEnum userRoleEnum = UserRoleEnum.getEnumByValue(loginUser.getUserRole());
        if (userRoleEnum == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 要求必须有管理员权限，但用户没有管理员权限，拒绝
        if (UserRoleEnum.ADMIN.equals(mustRoleEnum) && !UserRoleEnum.ADMIN.equals(userRoleEnum)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 通过权限校验，放行
        return joinPoint.proceed();
    }
}
