package com.nhlstenden.fleetmaster.common.entity;

import jakarta.persistence.*;
import com.nhlstenden.fleetmaster.common.geocoding.Coordinates;
import java.math.BigDecimal;

/** An address (table address, V2). Shared: used by orders now, by locations later. */
@Entity
@Table(name = "address")
public class Address
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "address_id")
    private Integer id;

    @Column(name = "street", nullable = false, length = 100)
    private String street;

    @Column(name = "house_number", nullable = false, length = 10)
    private String houseNumber;

    @Column(name = "postal_code", nullable = false, length = 10)
    private String postalCode;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    // Filled by the external PDOK service; NULL when PDOK does not know the address
    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    protected Address()
    {
        // required by JPA
    }

    public Address(String street, String houseNumber, String postalCode, String city, String countryCode)
    {
        this.street = street;
        this.houseNumber = houseNumber;
        this.postalCode = postalCode;
        this.city = city;
        this.countryCode = countryCode;
    }

    public Integer getId()
    {
        return this.id;
    }

    public String getStreet()
    {
        return this.street;
    }

    public String getHouseNumber()
    {
        return this.houseNumber;
    }

    public String getPostalCode()
    {
        return this.postalCode;
    }

    public String getCity()
    {
        return this.city;
    }

    public String getCountryCode()
    {
        return this.countryCode;
    }

    public void setCoordinates(Coordinates coordinates)
    {
        this.latitude = coordinates.latitude();
        this.longitude = coordinates.longitude();
    }

    public BigDecimal getLatitude()
    {
        return this.latitude;
    }

    public BigDecimal getLongitude()
    {
        return this.longitude;
    }
}
