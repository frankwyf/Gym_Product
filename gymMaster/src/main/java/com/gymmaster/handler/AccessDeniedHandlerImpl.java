package com.gymmaster.handler;

import com.alibaba.fastjson.JSON;
import com.gymmaster.common.BackMsg;
import com.gymmaster.utils.WebUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
public class AccessDeniedHandlerImpl implements AccessDeniedHandler {
    @Override
    public void handle(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse, AccessDeniedException e) throws IOException, ServletException {
        BackMsg<Object> result = BackMsg.error(HttpStatus.FORBIDDEN.value(),"Do not have permission!");
        String json = JSON.toJSONString(result);
        //处理异常
        httpServletResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
        WebUtils.renderString(httpServletResponse, json);
    }
}
