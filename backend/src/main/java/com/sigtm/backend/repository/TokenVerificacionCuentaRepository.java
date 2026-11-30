package com.sigtm.backend.repository;

import com.sigtm.backend.model.TokenVerificacionCuenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Acceso a los tokens de verificación de cuentas autoregistradas.
 */
@Repository
public interface TokenVerificacionCuentaRepository extends JpaRepository<TokenVerificacionCuenta, Long> {

    /**
     * Busca un token por su hash.
     *
     * @param token hash SHA-256 del token recibido
     * @return el token encontrado o vacío si no existe
     */
    Optional<TokenVerificacionCuenta> findByToken(String token);
}
