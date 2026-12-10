package com.nhlstenden.fleetmaster.billing.service;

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
}
