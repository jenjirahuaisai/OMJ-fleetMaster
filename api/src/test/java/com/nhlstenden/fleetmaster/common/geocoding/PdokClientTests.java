package com.nhlstenden.fleetmaster.common.geocoding;

import com.nhlstenden.fleetmaster.common.entity.Address;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// A fake PDOK server, so the tests also work without internet.
class PdokClientTests
{
    private final Address havenstraat = new Address("Havenstraat", "4", "8911 BE", "Leeuwarden", "NL");

    private MockRestServiceServer pdok;
    private PdokClient client;

    @BeforeEach
    void startFakePdok()
    {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://pdok.test");
        this.pdok = MockRestServiceServer.bindTo(builder).build();
        this.client = new PdokClient(builder.build());
    }

    private static String answerWith(String postcode, String point)
    {
        return """
                {"response": {"numFound": 1, "start": 0, "docs": [
                  {"postcode": "%s", "centroide_ll": "%s"}
                ]}}
                """.formatted(postcode, point);
    }

    @Test
    void aKnownAddressGetsItsCoordinatesInTheRightOrder()
    {
        this.pdok.expect(requestTo(startsWith("https://pdok.test/free?q=Havenstraat%204%208911BE%20Leeuwarden")))
                .andRespond(withSuccess(answerWith("8911BE", "POINT(5.79341234 53.20123456)"), MediaType.APPLICATION_JSON));

        Coordinates found = this.client.findCoordinates(this.havenstraat).orElseThrow();

        // PDOK sends longitude first; we must not swap them
        assertThat(found.latitude()).isEqualTo(new BigDecimal("53.201235"));
        assertThat(found.longitude()).isEqualTo(new BigDecimal("5.793412"));
        this.pdok.verify();
    }

    @Test
    void aResultWithAnotherPostalCodeIsNotUsed()
    {
        this.pdok.expect(requestTo(startsWith("https://pdok.test/free")))
                .andRespond(withSuccess(answerWith("1012JS", "POINT(4.89 52.37)"), MediaType.APPLICATION_JSON));

        assertThat(this.client.findCoordinates(this.havenstraat)).isEmpty();
    }

    @Test
    void anUnknownAddressHasNoCoordinates()
    {
        this.pdok.expect(requestTo(startsWith("https://pdok.test/free")))
                .andRespond(withSuccess("{\"response\": {\"numFound\": 0, \"docs\": []}}", MediaType.APPLICATION_JSON));

        assertThat(this.client.findCoordinates(this.havenstraat)).isEmpty();
    }

    @Test
    void anErrorOfPdokNeverStopsUs()
    {
        this.pdok.expect(requestTo(startsWith("https://pdok.test/free"))).andRespond(withServerError());

        assertThat(this.client.findCoordinates(this.havenstraat)).isEmpty();
    }

    @Test
    void noConnectionToPdokNeverStopsUs()
    {
        this.pdok.expect(requestTo(startsWith("https://pdok.test/free")))
                .andRespond(withException(new IOException("timeout")));

        assertThat(this.client.findCoordinates(this.havenstraat)).isEmpty();
    }

    @Test
    void aForeignAddressIsNotSentToPdok()
    {
        Address berlin = new Address("Hauptstrasse", "1", "10827", "Berlin", "DE");

        assertThat(this.client.findCoordinates(berlin)).isEmpty();
        this.pdok.verify(); // no request was made
    }

    @Test
    void specialCharactersAreRemovedFromTheSearchText()
    {
        Address address = new Address("Dam\" OR *:*", "1-a", "1012 JS", "Amsterdam", "NL");

        assertThat(PdokClient.searchText(address, "1012JS")).isEqualTo("Dam OR 1 a 1012JS Amsterdam");
    }
}