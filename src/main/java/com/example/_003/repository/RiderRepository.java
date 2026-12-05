package com.example._003.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example._003.entity.Rider;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RiderRepository extends JpaRepository<Rider, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Rider e where e.id = :id")
    Optional<Rider> findByIdForUpdate(@Param("id") Long id);

    List<Rider> findByStatus(String status);
    List<Rider> findByPositionIdAndStatus(Long positionId, String status);
    Optional<Rider> findByPhone(String phone);

    boolean existsByPhone(String phone);
}