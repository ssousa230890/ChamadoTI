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

-- Contas exclusivamente demonstrativas. Senha: ChamadoTI@2026
INSERT INTO usuario (nome,email,senha_hash,perfil,especialidade,ativo) VALUES ('Administrador','admin@chamadoti.local','$2a$12$tJio6qXdJKR7xKNcwxj9Su74lyKmb/SeE6uepSQPqo1weRISzJKZq','ADMIN',NULL,TRUE);
INSERT INTO usuario (nome,email,senha_hash,perfil,especialidade,ativo) VALUES ('Tecnico Demo','tecnico@chamadoti.local','$2a$12$tJio6qXdJKR7xKNcwxj9Su74lyKmb/SeE6uepSQPqo1weRISzJKZq','TECNICO','Suporte geral',TRUE);
INSERT INTO usuario (nome,email,senha_hash,perfil,especialidade,ativo) VALUES ('Solicitante Demo','solicitante@chamadoti.local','$2a$12$tJio6qXdJKR7xKNcwxj9Su74lyKmb/SeE6uepSQPqo1weRISzJKZq','SOLICITANTE',NULL,TRUE);
