package com.example._003.repository;

import com.example._003.entity.Rider;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RiderRepository extends JpaRepository<Rider, Long> {
    List<Rider> findByStatus(String status);
    List<Rider> findByPositionIdAndStatus(Long positionId, String status);
    Optional<Rider> findByPhone(String phone);

    boolean existsByPhone(String phone);
}