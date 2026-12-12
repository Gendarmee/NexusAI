package by.gendarme.billingservice.service;

import by.gendarme.billingservice.dto.CreatePlanRequest;
import by.gendarme.billingservice.entity.PlanEntity;
import by.gendarme.billingservice.exception.NotFoundException;
import by.gendarme.billingservice.repository.PlanRepository;
import by.gendarme.billingservice.util.JsonList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PlanService {

    private final PlanRepository planRepository;

    @Transactional(readOnly = true)
    public List<PlanEntity> listActive() {
        return planRepository.findByActiveTrueOrderBySortOrderAsc();
    }

    @Transactional(readOnly = true)
    public List<PlanEntity> listAll() {
        return planRepository.findAllByOrderBySortOrderAsc();
    }

    @Transactional(readOnly = true)
    public PlanEntity getRequired(String code) {
        return planRepository.findById(code.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException("Plan not found: " + code));
    }

    @Transactional
    public PlanEntity create(CreatePlanRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (planRepository.existsById(code)) {
            throw new IllegalArgumentException("Plan already exists: " + code);
        }
        PlanEntity entity = PlanEntity.builder()
                .code(code)
                .name(request.name().trim())
                .description(request.description())
                .priceCents(request.priceCents())
                .currency(request.currency().toUpperCase(Locale.ROOT))
                .tokens(request.tokens())
                .durationDays(request.durationDays())
                .features(JsonList.write(request.features()))
                .active(request.active() == null || request.active())
                .sortOrder(request.sortOrder() == null ? 0 : request.sortOrder())
                .build();
        return planRepository.save(entity);
    }

    @Transactional
    public PlanEntity update(String code, CreatePlanRequest request) {
        PlanEntity entity = getRequired(code);
        entity.setName(request.name().trim());
        entity.setDescription(request.description());
        entity.setPriceCents(request.priceCents());
        entity.setCurrency(request.currency().toUpperCase(Locale.ROOT));
        entity.setTokens(request.tokens());
        entity.setDurationDays(request.durationDays());
        entity.setFeatures(JsonList.write(request.features()));
        if (request.active() != null) {
            entity.setActive(request.active());
        }
        if (request.sortOrder() != null) {
            entity.setSortOrder(request.sortOrder());
        }
        return planRepository.save(entity);
    }

    @Transactional
    public void deactivate(String code) {
        PlanEntity entity = getRequired(code);
        entity.setActive(false);
        planRepository.save(entity);
    }
}
