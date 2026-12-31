package com.nhlstenden.fleetmaster.common.service;

import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.geocoding.Coordinates;
import com.nhlstenden.fleetmaster.common.geocoding.PdokClient;
import com.nhlstenden.fleetmaster.common.repository.AddressRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTests
{
    @Mock private AddressRepository addresses;
    @Mock private PdokClient pdok;

    @InjectMocks private AddressService service;

    private final Address address = new Address("Havenstraat", "4", "8911 BE", "Leeuwarden", "NL");

    @Test
    void aKnownAddressIsSavedWithCoordinates()
    {
        when(this.pdok.findCoordinates(this.address)).thenReturn(Optional.of(
                new Coordinates(new BigDecimal("53.201235"), new BigDecimal("5.793412"))));

        this.service.save(this.address);

        verify(this.addresses).save(this.address);
        assertThat(this.address.getLatitude()).isEqualTo(new BigDecimal("53.201235"));
        assertThat(this.address.getLongitude()).isEqualTo(new BigDecimal("5.793412"));
    }

    @Test
    void withoutAnAnswerOfPdokTheAddressIsStillSaved()
    {
        when(this.pdok.findCoordinates(this.address)).thenReturn(Optional.empty());

        this.service.save(this.address);

        verify(this.addresses).save(this.address);
        assertThat(this.address.getLatitude()).isNull();
    }
}