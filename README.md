# Diário Livre

App Android **open-source e local-first** de diário pessoal com reflexões,
fotos, áudio, lembretes e busca — construído do zero em Kotlin/Compose.

> **Clean-room:** este projeto foi desenvolvido a partir da observação
> funcional de um app de diário (manifesto, permissões, módulos e recursos
> públicos de um APK). Nenhum código, modelo de IA, animação ou texto foi
> copiado, e nenhuma marca de terceiros é utilizada. Nome, ícone e textos
> são originais.

## Funções do MVP

- Entradas de texto com título, categoria de reflexão e data
- Anexos de **foto** e **vídeo** (copiados para o armazenamento interno)
- Gravação e reprodução de **áudio**
- **Busca** instantânea no título e no corpo (Room)
- **Resumo local** de cada entrada: idioma provável, contagem de palavras,
  tempo de leitura e palavras-chave (`intelligence/TextInsights.kt`)
- **Lembretes** por entrada (1 hora, amanhã 9h, 7 dias) via WorkManager,
  com notificação que abre a entrada
- **Compressão de fotos** em segundo plano (máx. 1920 px, JPEG 85)
- **Bloqueio biométrico** opcional ao abrir o app (AndroidX Biometric)
- **Exportação** de todo o diário em Markdown
- Backup automático das regras de dados (`android:allowBackup`)

## Fora do MVP (planejado)

- Integração com **Health Connect** (sono/exercício) — a tela já existe em
  Configurações apenas como aviso; nenhum dado de saúde é coletado
- Sugestões de reflexão com modelo de linguagem local (TFLite/MediaPipe LLM)
- Sincronização opcional pelo usuário (local-first primeiro)
- Criptografia de anexos em repouso

## Requisitos

- Android 8.0+ (API 26)
- JDK 17+
- Android SDK 35 + Build Tools

## Como compilar

### No GitHub Actions (recomendado)
Cada push na branch `main` dispara o workflow `.github/workflows/android.yml`,
que baixa o Gradle 8.9 + Android SDK 35, compila o APK de debug e publica como
artifact na aba **Actions** do repositório:
https://github.com/Julinho8i/diario-livre/actions

### Localmente
```bash
# Gere o Gradle Wrapper uma vez (precisa de conexão e ~1 GB de RAM livre):
gradle wrapper --gradle-version 8.9 --distribution-type bin

./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

> O `gradle/wrapper/gradle-wrapper.jar` não acompanha este scaffold porque não
> houve memória suficiente para gerá-lo neste ambiente. No GitHub Actions o
> Gradle 8.9 é baixado diretamente, então não é necessário commitar o wrapper.
> As dependências são resolvidas via Google Maven e Maven Central conforme
> `gradle/libs.versions.toml`.

## Estrutura

```text
app/src/main/java/org/opendiario/app
├── MainActivity.kt        tema, bloqueio biométrico
├── DiarioApp.kt           inicialização (canal de notificações)
├── data/                  Room (entries/attachments), repositórios, DataStore
├── intelligence/          análise local de texto
├── media/                 cópia/compressão de anexos (WorkManager)
├── reminder/              WorkManager + notificações
├── export/                Markdown
└── ui/                    telas Compose (lista, editor, ajustes)
```

## Privacidade

- Sem conta, sem servidor e sem tracking: os dados ficam apenas no aparelho
- Permissões usadas: microfone (áudio), notificações, biometria e internet
  (apenas para futuras funções opcionais; nenhuma chamada de rede nesta versão)

## Licença

MIT — veja `LICENSE`.
