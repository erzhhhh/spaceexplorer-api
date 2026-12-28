package com.erzhena.spaceexplorer_api.repository;

import com.erzhena.spaceexplorer_api.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);
}
