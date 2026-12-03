package br.com.fpo.sgc.domain.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByNameAndActiveTrue(String name);
    Optional<User> findByPhone(String phone);

    // SELECT ... FOR UPDATE: serializa as aberturas de OS de um mesmo número pelo WhatsApp, para o limite
    // por hora não ser furado por mensagens simultâneas (WhatsAppServiceOrderIntakeService).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.phone = :phone")
    Optional<User> findByPhoneForUpdate(@Param("phone") String phone);
    boolean existsByEmail(String email);
    Page<User> findByActiveTrue(Pageable pageable);

    // Listagem com busca e filtros opcionais (null = sem filtro). `q` já chega como padrão LIKE
    // montado por SearchTerm.toLikePattern.
    @Query("SELECT u FROM User u " +
            "WHERE u.active = true " +
            "AND (:role IS NULL OR u.role = :role) " +
            "AND (:q IS NULL " +
            "OR LOWER(u.name) LIKE :q ESCAPE '!' " +
            "OR LOWER(u.email) LIKE :q ESCAPE '!')")
    Page<User> search(@Param("q") String q, @Param("role") Role role, Pageable pageable);
}
