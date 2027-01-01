package com.angusyang.baseplate.sample;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRequestRepository extends JpaRepository<ApplicationRequest, Long> {
    Page<ApplicationRequest> findByOwner(String owner, Pageable pageable);
}
