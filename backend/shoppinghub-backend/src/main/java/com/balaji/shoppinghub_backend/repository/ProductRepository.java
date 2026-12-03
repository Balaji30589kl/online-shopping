package com.balaji.shoppinghub_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.balaji.shoppinghub_backend.entity.Product;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Public catalogue: only products that have not been (soft) deleted. */
    List<Product> findByActiveTrueOrderByIdDesc();

    List<Product> findByActiveTrueAndCategoryIgnoreCaseOrderByIdDesc(String category);

    List<Product> findBySellerIdAndActiveTrueOrderByIdDesc(Long sellerId);

    long countByActiveTrue();

    /**
     * SELECT ... FOR UPDATE. Used during checkout so that two customers buying the last unit at
     * the same moment are serialised: the second transaction waits, then sees the reduced stock.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
}
