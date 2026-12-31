package com.nhlstenden.fleetmaster.common.geocoding;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.nhlstenden.fleetmaster.common.entity.Address;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client of the external PDOK Locatieserver: the free address service of the Dutch government.
 * Turns an address into coordinates. PDOK is a bonus, never a requirement: if it is down, slow or
 * does not know the address, the answer is empty and the order is saved without coordinates.
 */
@Component
public class PdokClient
{
    private static final Logger log = LoggerFactory.getLogger(PdokClient.class);

    // PDOK answers with "POINT(5.13287587 52.08884161)": LONGITUDE first, then latitude
    private static final Pattern POINT = Pattern.compile("POINT\\((-?[0-9.]+) (-?[0-9.]+)\\)");

    private final RestClient restClient;

    @Autowired
    public PdokClient(@Value("${fleetmaster.geocoding.url}") String url)
    {
        this(RestClient.builder().baseUrl(url).requestFactory(withTimeouts()).build());
    }

    // Used by the tests, with a fake PDOK server
    PdokClient(RestClient restClient)
    {
        this.restClient = restClient;
    }

    /** The coordinates of a Dutch address, or empty when PDOK does not know it or does not answer. */
    public Optional<Coordinates> findCoordinates(Address address)
    {
        if (!"NL".equals(address.getCountryCode()))
        {
            return Optional.empty(); // PDOK only knows Dutch addresses
        }

        String postalCode = address.getPostalCode().replace(" ", "");
        try
        {
            PdokAnswer answer = this.restClient.get()
                    .uri(uri -> uri.path("/free")
                            .queryParam("q", "{q}")
                            .queryParam("fq", "type:adres")
                            .queryParam("fl", "postcode,centroide_ll")
                            .queryParam("rows", 1)
                            .build(searchText(address, postalCode)))
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(PdokAnswer.class);
            return firstMatch(answer, postalCode);
        }
        catch (RestClientException ex)
        {
            // No address in the log: that is personal data
            log.warn("PDOK did not answer ({}), address saved without coordinates", ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    // Only letters, digits and spaces: PDOK gives characters like " : * a special meaning
    static String searchText(Address address, String postalCode)
    {
        return (address.getStreet() + " " + address.getHouseNumber() + " " + postalCode + " " + address.getCity())
                .replaceAll("[^\\p{L}\\p{N}]+", " ");
    }

    private static Optional<Coordinates> firstMatch(PdokAnswer answer, String postalCode)
    {
        if (answer == null || answer.response() == null || answer.response().docs() == null)
        {
            return Optional.empty();
        }
        // PDOK returns the "best" result, which can be another address: the postal code must be the same
        return answer.response().docs().stream()
                .filter(found -> postalCode.equalsIgnoreCase(found.postcode()))
                .findFirst()
                .flatMap(found -> parsePoint(found.point()));
    }

    static Optional<Coordinates> parsePoint(String point)
    {
        Matcher matcher = POINT.matcher(point == null ? "" : point);
        if (!matcher.matches())
        {
            return Optional.empty();
        }
        // 6 decimals, like the columns DECIMAL(9,6): about 10 cm
        BigDecimal longitude = new BigDecimal(matcher.group(1)).setScale(6, RoundingMode.HALF_UP);
        BigDecimal latitude = new BigDecimal(matcher.group(2)).setScale(6, RoundingMode.HALF_UP);
        return Optional.of(new Coordinates(latitude, longitude));
    }

    // The planner waits for this call, so never longer than a few seconds
    private static SimpleClientHttpRequestFactory withTimeouts()
    {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(1));
        factory.setReadTimeout(Duration.ofSeconds(2));
        return factory;
    }

    // ---- The part of PDOK's JSON that we need ----

    record PdokAnswer(PdokResult response)
    {
    }

    record PdokResult(List<PdokAddress> docs)
    {
    }

    record PdokAddress(String postcode, @JsonProperty("centroide_ll") String point)
    {
    }
}