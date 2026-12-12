package by.gendarme.chatservice.repository;

import by.gendarme.chatservice.entity.RequestLogEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

import java.util.UUID;

public interface RequestLogRepository extends ReactiveCrudRepository<RequestLogEntity, UUID> {
}
