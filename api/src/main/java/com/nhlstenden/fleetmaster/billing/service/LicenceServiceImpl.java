package com.nhlstenden.fleetmaster.billing.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;
import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;
import com.nhlstenden.fleetmaster.billing.repository.ActiveLicenceRepository;
import com.nhlstenden.fleetmaster.billing.repository.LicenceProcedures;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

@Service
public class LicenceServiceImpl implements LicenceService
{
    private final ActiveLicenceRepository activeLicences;
    private final LicenceProcedures licenceProcedures;

    public LicenceServiceImpl(ActiveLicenceRepository activeLicences, LicenceProcedures licenceProcedures)
    {
        this.activeLicences = activeLicences;
        this.licenceProcedures = licenceProcedures;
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

    @Override
    @Transactional // joins the caller's transaction (registration); starts one if called on its own
    public void startTrial(Integer companyId)
    {
        this.licenceProcedures.startTrial(companyId);
    }
}
