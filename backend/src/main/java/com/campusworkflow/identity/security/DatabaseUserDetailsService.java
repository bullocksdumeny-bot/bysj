package com.campusworkflow.identity.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.UserMapper;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final UserMapper userMapper;

    public DatabaseUserDetailsService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        return loadByUser(user);
    }

    public AuthenticatedUser loadById(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        return loadByUser(user);
    }

    private AuthenticatedUser loadByUser(User user) {
        return new AuthenticatedUser(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getDisplayName(),
                Boolean.TRUE.equals(user.getEnabled()),
                userMapper.findRoleCodes(user.getId()),
                userMapper.findPermissionCodes(user.getId())
        );
    }
}

