package com.gymmaster.handler;

import com.alibaba.fastjson.JSON;
import com.gymmaster.common.BackMsg;
import com.gymmaster.utils.WebUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
public class AuthenticationEntryPointImpl implements AuthenticationEntryPoint {
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e) throws IOException, ServletException {
        BackMsg<Object> result = BackMsg.error(HttpStatus.UNAUTHORIZED.value(),"not logged in, authentication failed!");
        String json = JSON.toJSONString(result);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        WebUtils.renderString(response, json);
    }
}
