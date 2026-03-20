package com.codehows.taelimbe.user.service;

import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import com.codehows.taelimbe.user.dto.UserCreateRequest;
import com.codehows.taelimbe.user.dto.UserResponse;
import com.codehows.taelimbe.user.dto.UserUpdateRequest;
import com.codehows.taelimbe.user.entity.User;
import com.codehows.taelimbe.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void createUser(UserCreateRequest request) {
        if (userRepository.existsByLoginId(request.getLoginId())) {
            throw new IllegalStateException("이미 사용 중인 아이디입니다.");
        }

        Store store = storeRepository.findById(request.getStoreId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 매장입니다."));

        User user = User.builder()
                .loginId(request.getLoginId())
                .password(passwordEncoder.encode(request.getPassword()))
                .name(request.getName())
                .phone(request.getPhone())
                .email(request.getEmail())
                .role(request.getRole())
                .store(store)
                .build();

        userRepository.save(user);
    }

    @Transactional
    public UserResponse createUserAndReturn(UserCreateRequest request) {
        if (userRepository.existsByLoginId(request.getLoginId())) {
            throw new IllegalStateException("이미 사용 중인 아이디입니다.");
        }

        Store store = storeRepository.findById(request.getStoreId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 매장입니다."));

        User user = User.builder()
                .loginId(request.getLoginId())
                .password(passwordEncoder.encode(request.getPassword()))
                .name(request.getName())
                .phone(request.getPhone())
                .email(request.getEmail())
                .role(request.getRole())
                .store(store)
                .build();

        User saved = userRepository.save(user);
        return UserResponse.from(saved);
    }

    public boolean isLoginIdTaken(String loginId) {
        return userRepository.existsByLoginId(loginId);
    }

    @Transactional
    public UserResponse updateUser(Long userId, UserUpdateRequest request) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "업데이트 대상 직원(UserId: " + userId + ")을 찾을 수 없습니다."
                ));

        if (request.getLoginId() != null && !request.getLoginId().equals(target.getLoginId())) {
            if (userRepository.existsByLoginId(request.getLoginId())) {
                throw new IllegalStateException("이미 사용 중인 아이디입니다.");
            }
            target.changeLoginId(request.getLoginId());
        }

        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            target.changePassword(passwordEncoder.encode(request.getPassword()));
        }

        target.updateProfile(request.getName(), request.getPhone(), request.getEmail());

        if (request.getStoreId() != null) {
            Store store = storeRepository.findById(request.getStoreId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "매장(StoreId: " + request.getStoreId() + ")을 찾을 수 없습니다."
                    ));
            target.assignStore(store);
        }

        if (request.getRole() != null) {
            target.changeRole(request.getRole());
        }

        return UserResponse.from(target);
    }

    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 ID의 직원을 찾을 수 없습니다: " + userId));
        user.softDelete();
    }

    public Page<User> findUsersPage(int page, int size, Long storeId) {
        PageRequest pageable = PageRequest.of(page, size);
        if (storeId != null) {
            return userRepository.findByStore_StoreId(storeId, pageable);
        }
        return userRepository.findAll(pageable);
    }

    public User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found. userId=" + userId
                ));
    }
}
