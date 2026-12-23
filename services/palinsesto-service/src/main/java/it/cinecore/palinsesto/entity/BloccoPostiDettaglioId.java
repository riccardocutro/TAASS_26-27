package it.cinecore.palinsesto.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class BloccoPostiDettaglioId implements Serializable {
    private UUID bloccoId;
    private UUID postoId;

    public BloccoPostiDettaglioId() {
    }

    public BloccoPostiDettaglioId(UUID bloccoId, UUID postoId) {
        this.bloccoId = bloccoId;
        this.postoId = postoId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BloccoPostiDettaglioId that)) return false;
        return Objects.equals(bloccoId, that.bloccoId) && Objects.equals(postoId, that.postoId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bloccoId, postoId);
    }
}
