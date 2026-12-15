package com.nhlstenden.fleetmaster.order.dto;

import com.nhlstenden.fleetmaster.order.entity.RouteStop;
import com.nhlstenden.fleetmaster.order.entity.StopType;

import java.time.LocalDateTime;

public record RouteStopResponse(Integer id, StopType type, LocalDateTime recordedAt, AddressResponse address, String note)
{
    public static RouteStopResponse from(RouteStop stop)
    {
        return new RouteStopResponse(stop.getId(), stop.getStopType(), stop.getRecordedAt(),
                AddressResponse.from(stop.getAddress()), stop.getNote());
    }
}