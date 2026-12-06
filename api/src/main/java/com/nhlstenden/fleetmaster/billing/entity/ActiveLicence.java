package com.nhlstenden.fleetmaster.billing.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A company's current licence, read from the view v_api_active_licence (V404).
 * Licence data is financial: the API may only read this view, never the tables (@Immutable).
 */
@Entity
@Immutable
@Table(name = "v_api_active_licence")
public class ActiveLicence
{
    @Id
    @Column(name = "company_id")
    private Integer companyId;

    @Column(name = "licence_id")
    private Integer licenceId;

    @Column(name = "level_code")
    private String levelCode;

    @Column(name = "level_name")
    private String levelName;

    @Column(name = "monthly_price")
    private BigDecimal monthlyPrice;

    @Column(name = "max_vehicles")
    private int maxVehicles;

    @Column(name = "max_drivers")
    private int maxDrivers;

    @Column(name = "max_active_orders")
    private int maxActiveOrders;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "is_trial")
    private boolean trial;

    @Column(name = "discount_percentage")
    private BigDecimal discountPercentage;

    @Column(name = "discount_valid_to")
    private LocalDate discountValidTo;

    protected ActiveLicence()
    {
        // required by JPA
    }

    // Used by tests; the application only reads licences from the view.
    public ActiveLicence(Integer companyId, Integer licenceId, String levelCode, String levelName,
                         BigDecimal monthlyPrice, int maxVehicles, int maxDrivers, int maxActiveOrders,
                         LocalDate startDate, LocalDate endDate, boolean trial,
                         BigDecimal discountPercentage, LocalDate discountValidTo)
    {
        this.companyId = companyId;
        this.licenceId = licenceId;
        this.levelCode = levelCode;
        this.levelName = levelName;
        this.monthlyPrice = monthlyPrice;
        this.maxVehicles = maxVehicles;
        this.maxDrivers = maxDrivers;
        this.maxActiveOrders = maxActiveOrders;
        this.startDate = startDate;
        this.endDate = endDate;
        this.trial = trial;
        this.discountPercentage = discountPercentage;
        this.discountValidTo = discountValidTo;
    }

    public Integer getCompanyId()
    {
        return this.companyId;
    }

    public Integer getLicenceId()
    {
        return this.licenceId;
    }

    public String getLevelCode()
    {
        return this.levelCode;
    }

    public String getLevelName()
    {
        return this.levelName;
    }

    public BigDecimal getMonthlyPrice()
    {
        return this.monthlyPrice;
    }

    public int getMaxVehicles()
    {
        return this.maxVehicles;
    }

    public int getMaxDrivers()
    {
        return this.maxDrivers;
    }

    public int getMaxActiveOrders()
    {
        return this.maxActiveOrders;
    }

    public LocalDate getStartDate()
    {
        return this.startDate;
    }

    public LocalDate getEndDate()
    {
        return this.endDate;
    }

    public boolean isTrial()
    {
        return this.trial;
    }

    public BigDecimal getDiscountPercentage()
    {
        return this.discountPercentage;
    }

    public LocalDate getDiscountValidTo()
    {
        return this.discountValidTo;
    }
}
