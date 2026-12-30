package com.nhlstenden.fleetmaster.order.entity;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.common.entity.Address;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * One moment the driver recorded (table route_stop, V300). History: insert only,
 * so every column is updatable = false. Saving a DEPARTURE or ARRIVAL makes the
 * trigger (V301) move the order and the vehicle along.
 */
@Entity
@Table(name = "route_stop")
public class RouteStop
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stop_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private TransportOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "stop_type", nullable = false, length = 20, updatable = false)
    private StopType stopType;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime recordedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by", nullable = false, updatable = false)
    private UserAccount recordedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "address_id", updatable = false)
    private Address address;

    @Column(name = "note", length = 255, updatable = false)
    private String note;

    protected RouteStop()
    {
        // required by JPA
    }

    public RouteStop(TransportOrder order, StopType stopType, LocalDateTime recordedAt,
                     UserAccount recordedBy, Address address, String note)
    {
        this.order = order;
        this.stopType = stopType;
        this.recordedAt = recordedAt;
        this.recordedBy = recordedBy;
        this.address = address;
        this.note = note;
    }

    public Integer getId()
    {
        return this.id;
    }

    public TransportOrder getOrder()
    {
        return this.order;
    }

    public StopType getStopType()
    {
        return this.stopType;
    }

    public LocalDateTime getRecordedAt()
    {
        return this.recordedAt;
    }

    public UserAccount getRecordedBy()
    {
        return this.recordedBy;
    }

    public Address getAddress()
    {
        return this.address;
    }

    public String getNote()
    {
        return this.note;
    }
}
