# Apresentação do ChamadoTI

- [Slides em PDF — sete páginas em 16:9](ChamadoTI_Apresentacao_Java.pdf)
- [Roteiro de fala — cinco minutos](ROTEIRO_5_MINUTOS.md)
- [Fonte editável dos slides em HTML](slides.html)

Os slides incluem capturas reais da fila, do Kanban e do dashboard de uma instância H2 em memória com perfil `demo`. As duas imagens de código foram renderizadas diretamente de trechos de `ItsmDto.java` e `CicloVidaChamado.java`, com numeração original. Os prints estão em `assets/`; não utilizam dados pessoais da base local.

## Reproduzir o PDF

O PDF e as imagens estão prontos para uso. Para atualizar as capturas, são necessários JDK 21, Node.js e Microsoft Edge, além do build do projeto:

```powershell
mvn package
npm install --prefix .tools/browser playwright@1.65.2
node docs/apresentacao/capturar.cjs
node docs/apresentacao/gerar-pdf.cjs
```

O script de captura inicia e encerra uma instância temporária com banco em memória e porta livre. `gerar-pdf.cjs` lê os trechos reais do código, verifica o layout e gera o PDF. Prévias de revisão ficam em `.tools/apresentacao-previas`, fora do versionamento.

A referência de 64 testes vem dos relatórios do último build validado em 10/12/2026. As capturas da apresentação foram produzidas em 14/12/2026.
