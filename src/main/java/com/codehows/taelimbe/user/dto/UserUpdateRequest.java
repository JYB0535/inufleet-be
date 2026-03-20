package com.codehows.taelimbe.user.dto;

import com.codehows.taelimbe.user.constant.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.Length;

@Getter
@Setter
public class UserUpdateRequest {

    private String loginId;

    @Length(min = 8, max = 16, message = "비밀번호는 8자 이상, 16자 이하로 입력해주세요.")
    private String password;

    private String name;

    @Pattern(regexp = "^\\d{2,3}-\\d{3,4}-\\d{4}$", message = "전화번호는 하이픈(-)을 포함한 올바른 형식(예: 010-1234-5678)으로 입력해주세요.")
    private String phone;

    @Email(message = "이메일 형식으로 입력해주세요.")
    private String email;

    private Role role;

    private Long storeId;
}
