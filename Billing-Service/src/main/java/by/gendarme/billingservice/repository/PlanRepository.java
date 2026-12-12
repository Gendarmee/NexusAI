package by.gendarme.billingservice.repository;

import by.gendarme.billingservice.entity.PlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlanRepository extends JpaRepository<PlanEntity, String> {

    List<PlanEntity> findByActiveTrueOrderBySortOrderAsc();

    List<PlanEntity> findAllByOrderBySortOrderAsc();
}
