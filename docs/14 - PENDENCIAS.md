# 14 — Pendências Conhecidas

## Pendências Funcionais, Técnicas e de Infraestrutura
1. **Provisionamento Vivo de VPS e Dependências Externas (Fase 02/03):** Embora controllers, serviços, middlewares, Nginx e script de backup já existam em `backend/` e `OutboxSyncCoordinator` já opere no Android, resta executar `composer install` no servidor Laravel, provisionar VPS Linux + MySQL + domínio HTTPS real (substituindo `api.qrcashgame.invalid`) e adicionar `WorkManager` ao `build.gradle.kts` quando o ambiente tiver acesso ao repositório Maven/Gradle.
2. **Decodificação ML Kit e Worker SEFAZ ao Vivo (Fase 04):** A câmera ao vivo (`Camera2`), o parser brasileiro (`NfeQrParser` Módulo-11/CNPJ/UF), o controle anti-duplicidade SHA-256 e `ReceiptController`/`SefazAdapterResolver` já estão prontos; resta adicionar ML Kit Barcode Scanning (após acesso Maven) para leitura automática de pixels em câmera/galeria e ativar o worker assíncrono SEFAZ por UF com certificados/anti-bot no backend.
3. **Conta AdMob de Produção e SDK Maven (`play-services-ads` / UMP) (Fase 10):** A arquitetura modular (`AdMobCoordinator`, persistência UMP em DataStore, controle de cooldown/cota, IDs oficiais de teste, `AdMobSsvController` e fila `AD_REWARD_SSV`) já está implementada; resta vincular o SDK oficial via Maven quando houver rede e ativar chaves de produção com validação criptográfica ECDSA (`ADMOB_SSV_SIGNATURE_ENFORCED=true`), mantendo recompensa estritamente em `QR-XP`.
4. **Paridade Oficial de `U$-D` e Integração PIX (Fase 14):** Definição jurídica e financeira pela gestão do produto antes de habilitar resgates reais.
5. **Verificação em dispositivo físico / Streaming Emulator:** Validar visualmente o Tour Inicial atualizado (Bloco 03), animações 3D, sincronização de carteira, vínculo de código em `FriendsScreen`, TalkBack, escalas de fonte e densidade em telas compactas e tablets.
6. **Robolectric SDK 36 em ambiente offline:** `ExampleRobolectricTest` requer acesso à rede/Maven para baixar `android-all` da SDK 36 (bloqueado no container offline); executar em ambiente com cache Gradle completo ou CI.

## Pendências de Produto e Documentação Aguardando Autorização
7. **Bloco 01 — Anotação 007 (Pendente de aprovação definitiva — NÃO implementada):** Reformulação da descrição do `U$-D` no card da segunda tela de apresentação (remover expressão `"unidade virtual"` com texto sugerido: *"U$-D: a cada 100 mil QR-COINS acumulados, você poderá convertê-los em 1 U$-D. Sua meta inicial é alcançar 500 U$-D."*), preservando descrição do `QR-COIN`, regras de conversão e ausência de equivalência monetária não prevista.
8. **Pendência Documental — QR GAME (Etapa posterior, mediante autorização):**
   - **01. Regulamento do Programa de Recompensas** (especificando natureza das unidades de recompensa, regras de acumulação, critérios de conversão, condições de resgate, equivalência financeira quando aplicável, condições de elegibilidade, restrições e responsabilidades).
   - **02. Termos de Uso.**
   - **03. Política de Privacidade.**
