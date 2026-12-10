# tcl-optical-cec-volume

Mantém o **controle de volume por HDMI-CEC** funcionando em TVs TCL com Google TV quando o **som sai pela saída óptica** (S/PDIF).

*English: keeps HDMI-CEC volume control (System Audio Mode) alive on TCL Google TVs while audio goes out through the optical port. Useful for receivers / home theaters that speak CEC but have no ARC. Also includes an optional "painting" picture profile applied only while the screensaver is on. No root needed, only ADB.*

## O problema

Cenário típico: um receiver ou home theater que tem HDMI-CEC mas **não tem ARC** (ou o ARC não funciona). O áudio vai da TV para ele pelo cabo óptico, e o HDMI fica só para os comandos (ligar/desligar junto, volume pelo controle da TV).

Nas TVs TCL isso não funciona de fábrica: ao escolher **Saída de áudio → Óptica**, a TV desliga o "controle de áudio do sistema" do CEC. O controle da TV deixa de mandar volume para o receiver, e muitas vezes o receiver ainda fica mudo.

## O que este projeto faz

| Peça | O que é |
|---|---|
| `cec_keep.sh` | Um vigia que roda na TV. A cada 10 s, se a saída é óptica e o controle de áudio por CEC está desligado, religa. |
| `art_mode.sh` | Um segundo vigia, independente do primeiro: aplica um perfil de imagem "pintura" só enquanto a proteção de tela está ativa. Veja [Modo pintura](#modo-pintura-na-proteção-de-tela). |
| `install.sh` | Instala e inicia os vigias pelo adb, a partir de um computador ou celular na mesma rede. |
| `app/` | App mínimo para a TV ("Volume HDMI Fix"). Inicia os vigias sozinho quando a TV liga ou volta do standby, e serve de atalho manual. |

Resultado: som só pelo óptico, volume e mudo do controle da TV indo para o receiver por HDMI.

## Requisitos

- TV TCL com Google TV. Testado em uma **TCL A400M** (plataforma G15, Android 14, Realtek RTD2881). Outros modelos TCL com o mesmo firmware devem se comportar igual, mas não foram testados.
- **Depuração USB** ligada na TV (Configurações → Sistema → Sobre → toque 7 vezes em "Versão do SO do Android TV" → Opções do desenvolvedor). Nesse modelo isso já abre o adb pela rede na porta 5555.
- Receiver ligado na porta **HDMI ARC/eARC** da TV, pela porta HDMI OUT dele, e no cabo óptico.
- Na TV: HDMI-CEC ligado e saída de áudio em **Óptica**.
- Para instalar: `adb`. Para compilar o app: JDK 17+, `python3` e `curl`.

## Uso rápido (só os vigias)

```sh
./install.sh <ip-da-tv>
```

Na primeira conexão a TV pergunta "Permitir a depuração USB?"; marque "Sempre permitir" e aceite.

Isso já resolve, mas os vigias **morrem** quando a TV fica muito tempo em standby ou reinicia. Para não precisar rodar de novo, instale o app.

## App para a TV (automático)

```sh
cd app
./build.sh
adb -s <ip-da-tv>:5555 install -r out/cecfix.apk
```

Depois abra **uma vez** o "Volume HDMI Fix" nos apps da TV e aceite o aviso de depuração USB (marque "Sempre permitir"). A partir daí:

- quando a TV liga ou volta do standby, o app religa tudo **em segundo plano**, sem abrir tela;
- abrir o app manualmente faz o mesmo (tela preta, fecha sozinha em alguns segundos).

### Por que é preciso compilar

O app precisa de permissão de shell para mexer no CEC, e a única forma sem root é falar com o adb da própria TV (`127.0.0.1:5555`). Para isso ele carrega uma **chave adb própria**, gerada pelo `build.sh` na sua máquina. Quem tiver essa chave e acesso à sua rede consegue um shell adb na TV, então:

- não existe APK pronto para baixar aqui, de propósito;
- `appkey`, `appkey.pub`, `ks.p12` e `Keys.java` estão no `.gitignore`. **Não publique** esses arquivos nem o APK gerado.

O build não usa Android SDK nem Gradle: `javac` + D8 (do `r8.jar`) + um gerador de `AndroidManifest.xml` binário em Python (`axml.py`) + `apksig` para assinar. As bibliotecas são baixadas por `fetch-libs.sh`.

## Como funciona

O que foi apurado lendo o estado da TV (`dumpsys hdmi_control`, `logcat`) e o comportamento do serviço de HDMI da TCL:

1. **A saída de áudio escolhida fica em `settings global tcl_device_out_type`.** Valores vistos: `1` automático, `2` alto-falantes, `16` HDMI ARC, `32` óptica.
2. **Ao mudar para um valor que não seja automático nem ARC**, a TV grava `system_audio_control = 0` na configuração de CEC. É isso que mata o volume pelo controle.
3. **Sempre que a TV redescobre o receiver** (ao acordar, ao religar o receiver), ela consulta o modo de áudio do sistema e, se a saída não inclui ARC, **desliga de novo**. Por isso ligar uma vez só não basta e existe o vigia.
4. **O que o vigia executa** quando encontra o modo desligado, com a TV acordada e um sistema de áudio (endereço lógico 5) presente no CEC:
   ```sh
   cmd hdmi_control cec_setting set system_audio_control 1
   cmd hdmi_control setsam on
   ```
   Com isso a TV passa a enviar as teclas de volume como `<User Control Pressed>` para o receiver, e o áudio continua roteado para o S/PDIF.
5. **No standby longo a TV não reinicia**, ela suspende e mata processos em segundo plano, inclusive o vigia. `BOOT_COMPLETED` não é emitido nesse caso; a TCL emite `tcl.sys.intent.action.STR_RESUME_COMPLETED` ao terminar de acordar. O app escuta os dois e reinicia o vigia (e confere de novo 20 s depois).

## Modo pintura na proteção de tela

A proteção de tela do Google TV (modo ambiente) usa o mesmo ajuste de imagem dos apps, então quadros e fotos aparecem com cara de TV: brilhantes, contrastados e nítidos demais. O `art_mode.sh` troca o ajuste só enquanto a proteção de tela está no ar, para a imagem parecer mais uma pintura ou impressão fosca na parede:

| Ajuste | Valor do perfil | Por quê |
|---|---|---|
| Luz de fundo | 10 | A tela deixa de "emitir luz" como TV. |
| Contraste | 85 | Pretos menos profundos, aspecto fosco. |
| Saturação | 44 | Cores um pouco mais contidas, como pigmento. |
| Nitidez | 0 | Sem realce artificial de bordas. |

Os valores ficam no topo do script; edite a gosto e reinstale (`./install.sh` ou recompile o app).

Como funciona:

- A cada 2 s o script olha `dumpsys power`. Ao ver `mWakefulness=Dreaming`, guarda os valores atuais em `/data/local/tmp/art_saved` e aplica o perfil. Ao sair da proteção de tela, reaplica os valores guardados.
- Os ajustes passam pelo serviço de imagem da TCL (`service call tcl_tv_display ...`) no modo **só aplicar, sem gravar**. Suas configurações de imagem salvas nunca são alteradas.
- Depois de sair da proteção de tela, a imagem normal pode levar até 2 s para voltar.
- Para não usar o modo pintura, apague `art_mode.sh` da TV e não o inicie (ou deixe os valores iguais aos seus).

Para a proteção de tela entrar mais cedo (o padrão é 10 minutos parada), ajuste o tempo de inatividade, em milissegundos. Exemplo para 2 minutos:

```sh
adb -s <ip-da-tv>:5555 shell settings put system screen_off_timeout 120000
```

Os números das chamadas (`100`/`101` luz de fundo, `31`/`32` contraste, `37`/`38` saturação, `35`/`36` nitidez) vêm da interface desse serviço no firmware testado e podem mudar em outros modelos ou versões.

## Limitações conhecidas

- **O aviso "A saída de áudio através de fibras ópticas não suporta o ajuste do volume" continua aparecendo** a cada tecla de volume. Ele está fixo no código da interface de volume da TCL para a saída óptica, sem configuração que o desligue. Só sairia modificando o sistema (root).
- **Com a TV ligada e em óptico, o receiver é religado** alguns segundos depois de você desligá-lo, porque religar o modo de áudio do sistema acorda o aparelho.
- **Se a depuração USB for desligada** (ou as autorizações revogadas), nada disso funciona até ligar/autorizar de novo.
- O vigia confere a cada 10 s; depois de acordar a TV, o volume pode levar até uns 30 s para responder.

## Alternativas que foram testadas e descartadas

- **Saída "Automático"**: a TV mantém o controle por CEC sozinha e não mostra o aviso, e o óptico continua ativo. Mas os alto-falantes da TV tocam junto com o receiver, e o volume deles acompanha as teclas.
- **Saída "HDMI ARC"**: só serve se o receiver aceitar ARC. Um receiver sem ARC responde `<Feature Abort>` ao `<Request ARC Initiation>` e não sai som.

## Desinstalar

```sh
adb -s <ip-da-tv>:5555 uninstall tv.cecfix
adb -s <ip-da-tv>:5555 shell 'rm /data/local/tmp/cec_keep.sh /data/local/tmp/art_mode.sh'
```

Os vigias em execução param sozinhos no próximo standby longo ou reinício da TV.

## Aviso

Projeto independente, sem relação com a TCL ou o Google. Usa apenas comandos de shell disponíveis pelo adb; não altera o sistema da TV. Use por sua conta e risco.

## Licença

MIT. Veja [LICENSE](LICENSE).
