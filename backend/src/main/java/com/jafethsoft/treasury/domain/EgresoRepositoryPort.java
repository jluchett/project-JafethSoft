package com.jafethsoft.treasury.domain;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Puerto de persistencia puro para el agregado de egresos de Caja Menor ({@code caja_menor}).
 */
public interface EgresoRepositoryPort {

    Egreso insert(NuevoEgresoData data);

    Optional<Egreso> findByNumero(long numero);

    EgresoPageResult findPage(EgresoFiltro filtro);

    Optional<LockedEgresoState> lockByNumeroForUpdate(long numero);

    boolean markAsAnnulled(long id, long anuladoPor, OffsetDateTime anuladoEn, String motivoAnulacion);
}
