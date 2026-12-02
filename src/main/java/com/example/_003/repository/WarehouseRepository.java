package com.example._003.repository;

import com.example._003.entity.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {
    List<Warehouse> findByParentId(Long parentId);

    Optional<Warehouse> findByName(String name);
}