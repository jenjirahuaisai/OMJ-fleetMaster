package com.nhlstenden.fleetmaster.billing.service;

import org.springframework.stereotype.Service;

import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;
import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;
import com.nhlstenden.fleetmaster.billing.repository.ActiveLicenceRepository;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

@Service
public class LicenceServiceImpl implements LicenceService
{
    private final ActiveLicenceRepository activeLicences;

    public LicenceServiceImpl(ActiveLicenceRepository activeLicences)
    {
        this.activeLicences = activeLicences;
    }

    @Override
    public LicenceResponse getActiveLicence(Integer companyId)
    {
        return this.activeLicences.findById(companyId)
                .map(LicenceResponse::from)
                .orElseThrow(() -> new NotFoundException("Your company has no active licence"));
    }

    @Override
    public void checkCanAdd(Integer companyId, LimitType type, long currentCount)
    {
        ActiveLicence licence = this.activeLicences.findById(companyId)
                .orElseThrow(() -> new ConflictException(
                        "Your company has no active licence, so no " + type.label() + " can be added"));

        int max = type.maxFor(licence);
        if (currentCount >= max)
        {
            throw new ConflictException("Licence limit reached: your " + licence.getLevelName()
                    + " licence allows at most " + max + " " + type.label()
                    + ". Upgrade your licence to add more.");
        }
    }
}
