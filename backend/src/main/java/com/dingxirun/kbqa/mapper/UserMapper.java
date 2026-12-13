package com.dingxirun.kbqa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dingxirun.kbqa.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface UserMapper extends BaseMapper<User> {

    @Select("""
            SELECT user_id, username, password_hash, real_name, email, phone, status, deleted, created_at, updated_at
            FROM sys_user
            WHERE username = #{username} AND deleted = 0
            LIMIT 1
            """)
    User findByUsername(@Param("username") String username);

    @Select("""
            SELECT r.role_code
            FROM sys_role r
            JOIN sys_user_role ur ON ur.role_id = r.role_id
            WHERE ur.user_id = #{userId}
            """)
    List<String> findRoleCodes(@Param("userId") Long userId);

    @Update("""
            UPDATE sys_user
            SET status = #{status}, updated_at = CURRENT_TIMESTAMP(3)
            WHERE user_id = #{userId} AND deleted = 0
            """)
    int updateStatus(@Param("userId") Long userId, @Param("status") Integer status);
}
