package com.example._003.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example._003.entity.Courier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CourierRepository extends JpaRepository<Courier, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Courier e where e.id = :id")
    Optional<Courier> findByIdForUpdate(@Param("id") Long id);

    Optional<Courier> findByPhone(String phone);
    boolean existsByPhone(String phone);
}