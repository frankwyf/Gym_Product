package com.gym.project.gymmaster.access;

import java.util.Set;

import com.gym.common.enums.UserStatus;
import com.gym.common.utils.SecurityUtils;
import com.gym.framework.security.service.SysPermissionService;
import com.gym.project.system.domain.SysUser;
import com.gym.project.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Returns the current admin session's permissions to the member service. */
@RestController
@RequiredArgsConstructor
public class OperationsAccessController {
    private final ISysUserService users;
    private final SysPermissionService permissions;

    public record Access(long userId, Set<String> permissions) {}

    @GetMapping("/gym/operations/access")
    public Access access() {
        // The admin security filter has already validated the session in Redis.
        Long id = SecurityUtils.getUserId();
        SysUser user = users.selectUserById(id);
        if (user == null || !UserStatus.OK.getCode().equals(user.getStatus())
                || !"0".equals(user.getDelFlag())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return new Access(id, permissions.getMenuPermission(user));
    }
}
