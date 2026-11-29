package com.nhlstenden.fleetmaster.common.repository;

import com.nhlstenden.fleetmaster.common.entity.LoadType;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface LoadTypeRepository extends Repository<LoadType, Integer>
{
    List<LoadType> findAllByOrderByCodeAsc();

    Optional<LoadType> findById(Integer id);

    Optional<LoadType> findByCode(String code);

    List<LoadType> findAllById(Iterable<Integer> ids);
}