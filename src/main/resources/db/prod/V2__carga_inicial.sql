INSERT INTO categoria (nome, descricao) VALUES
('Geral', 'Solicitacoes gerais de suporte'),
('Hardware', 'Equipamentos e perifericos'),
('Software', 'Sistemas e aplicativos'),
('Redes', 'Conectividade e acesso');

INSERT INTO regra_sla (categoria_id, prioridade, primeira_resposta_minutos, resolucao_minutos)
SELECT id, 'BAIXA', 480, 4320 FROM categoria;
INSERT INTO regra_sla (categoria_id, prioridade, primeira_resposta_minutos, resolucao_minutos)
SELECT id, 'MEDIA', 240, 1440 FROM categoria;
INSERT INTO regra_sla (categoria_id, prioridade, primeira_resposta_minutos, resolucao_minutos)
SELECT id, 'ALTA', 60, 480 FROM categoria;
INSERT INTO regra_sla (categoria_id, prioridade, primeira_resposta_minutos, resolucao_minutos)
SELECT id, 'CRITICA', 15, 240 FROM categoria;
