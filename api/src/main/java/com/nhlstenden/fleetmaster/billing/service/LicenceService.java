package com.nhlstenden.fleetmaster.billing.service;

import java.util.List;

import com.nhlstenden.fleetmaster.billing.dto.LicenceLevelResponse;
import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;

public interface LicenceService
{
    /** The company's current licence. Throws NotFoundException (404) if there is none. */
    LicenceResponse getActiveLicence(Integer companyId);

    /**
     * Call this BEFORE creating a vehicle, driver or order.
     * Pass how many the company has now. Throws ConflictException (409) if one more
     * would exceed the licence, or if the company has no active licence.
     *
     * Example (fleet): licenceService.checkCanAdd(companyId, LimitType.VEHICLES,
     *                                             vehicleRepository.countByCompanyId(companyId));
     */
    void checkCanAdd(Integer companyId, LimitType type, long currentCount);

    /**
     * Gives a newly registered company its 90-day trial (BASIC limits).
     * Call it inside the registration transaction: if it fails, the registration is rolled back.
     */
    void startTrial(Integer companyId);

    /** The price list: all licence levels, cheapest first. */
    List<LicenceLevelResponse> getLevels();

    /**
     * Upgrade / downgrade, or turn the trial into a paid licence. 409 when the company already
     * has that level or uses more than the new level allows. When a company that accepted an
     * invitation starts paying, the invitation discount is activated for both companies.
     */
    LicenceResponse changeLevel(Integer companyId, String levelCode);
}
