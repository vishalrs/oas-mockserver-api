package com.example.oasmockserverapi.repository;

import com.example.oasmockserverapi.model.Specification;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpecificationRepository extends JpaRepository<Specification, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Specification s where s.id = :id")
    Optional<Specification> findByIdForUpdate(@Param("id") String id);
}
