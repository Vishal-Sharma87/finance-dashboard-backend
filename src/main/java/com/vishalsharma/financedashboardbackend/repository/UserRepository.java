package com.vishalsharma.financedashboardbackend.repository;

import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    /*
    * the method to fetch ADMIN in near Instant time
    * application runner will call this at the start (only ones) to check is there an ADMIN or not
    */
    boolean existsByRole(Role role);
}