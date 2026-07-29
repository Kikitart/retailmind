package com.retailmind.server.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.retailmind.server.entity.SysRole;
import com.retailmind.server.entity.SysUser;
import com.retailmind.server.mapper.SysRoleMapper;
import com.retailmind.server.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements org.springframework.security.core.userdetails.UserDetailsService {

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;

    @Override
    public LoginUser loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, username)
                        .last("LIMIT 1")
        );

        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }

        SysRole role = sysRoleMapper.selectById(user.getRoleId());
        if (role == null || !Boolean.TRUE.equals(role.getEnabled())) {
            throw new UsernameNotFoundException("用户角色不存在或已禁用");
        }

        return new LoginUser(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getRealName(),
                role.getRoleCode(),
                role.getRoleName(),
                Boolean.TRUE.equals(user.getEnabled())
        );
    }
}
