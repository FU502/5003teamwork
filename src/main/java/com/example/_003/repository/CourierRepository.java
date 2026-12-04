package com.example._003.repository;

import com.example._003.entity.Courier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CourierRepository extends JpaRepository<Courier, Long> {
    Optional<Courier> findByPhone(String phone);
    boolean existsByPhone(String phone);
}