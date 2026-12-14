ALTER TABLE chamado ADD COLUMN cancelado_em TIMESTAMP;
CREATE INDEX idx_chamado_sla ON chamado(limite_resolucao, status);
CREATE INDEX idx_historico_visibilidade ON historico(chamado_id, visibilidade, id);
