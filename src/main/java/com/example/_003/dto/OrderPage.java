package com.example._003.dto;

import com.example._003.entity.DeliveryOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

public record OrderPage(List<DeliveryOrder> items, int page, int pageSize, boolean hasMore) {
    public static Pageable request(int page, int pageSize) {
        if (page < 1 || page > 1_000_000 || pageSize < 1 || pageSize > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "页码或每页数量超出范围");
        }
        return PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    }

    public static OrderPage from(Page<DeliveryOrder> page) {
        return new OrderPage(page.getContent(), page.getNumber() + 1, page.getSize(), page.hasNext());
    }
}
