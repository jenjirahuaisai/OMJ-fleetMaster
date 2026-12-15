package com.nhlstenden.fleetmaster.order.repository;

import com.nhlstenden.fleetmaster.order.entity.RouteStop;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.List;

// Insert and read only: recorded stops are history (no UPDATE/DELETE right, V302)
public interface RouteStopRepository extends Repository<RouteStop, Integer>
{
    RouteStop save(RouteStop stop);

    @EntityGraph(attributePaths = {"address", "recordedBy"})
    List<RouteStop> findAllByOrder_IdOrderByRecordedAtAsc(Integer orderId);
}
