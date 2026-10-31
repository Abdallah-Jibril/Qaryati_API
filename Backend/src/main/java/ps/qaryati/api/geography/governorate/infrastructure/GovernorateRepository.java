package ps.qaryati.api.geography.governorate.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.governorate.domain.Governorate;

import java.util.List;
import java.util.UUID;

public interface GovernorateRepository extends Repository<Governorate, UUID>
{
    List<Governorate> findAllByOrderByEnglishNameAsc();

    boolean existsById(UUID id);
}