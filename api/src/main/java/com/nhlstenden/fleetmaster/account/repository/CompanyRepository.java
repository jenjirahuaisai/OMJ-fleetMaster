package com.nhlstenden.fleetmaster.account.repository;

import com.nhlstenden.fleetmaster.account.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Integer> {
}
