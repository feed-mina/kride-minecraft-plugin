# KRIDE 마인크래프트 플러그인

> **이 저장소는 더 쓰지 않습니다 (2026-12-12).**
> 같은 일을 하는 플러그인이 KMovement 저장소 안에 있어 그쪽 하나만 남기기로 했습니다.
> 앞으로는 [feed-mina/KMovement 의 `subproject/minecraft-plugin`](https://github.com/feed-mina/KMovement/tree/main/subproject/minecraft-plugin) 을 씁니다.
> 이 저장소의 플러그인 파일을 게임 서버에 넣지 마세요. KMovement 것과 같은 명령(`/kride`)을 써서 함께 넣으면 부딪힙니다.
> 아래 내용은 기록으로만 남겨 둡니다.

KRIDE에서 모은 블록 기념품을 마인크래프트 자바 에디션 서버의 내 자리에 세우는 Paper 플러그인입니다.

마인크래프트 공식 제품이 아닙니다. Mojang, Microsoft의 승인을 받았거나 관련이 있는 것이 아닙니다.

## 하는 일

1. 플레이어가 KRIDE 웹의 "내 성지 도감" 화면에서 연결 코드(8글자, 10분)를 받습니다.
2. 게임에서 `/kride 코드` 를 입력하면 KRIDE 계정과 게임 계정이 이어집니다.
3. 그 사람의 자리에 성지에서 받은 블록과 사진으로 만든 블록이 세워집니다.
4. 다음부터는 접속할 때마다 새로 받은 블록이 더해지고, 웹에서 지운 사진 블록은 사라집니다.

| 명령 | 하는 일 |
|---|---|
| `/kride 코드` | 연결 코드로 계정을 잇고 내 자리에 블록을 세운 뒤 그곳으로 이동 |
| `/kride` | 블록을 새로 받아 세우고 내 자리로 이동 |

## 자리 배치

- 사람마다 자리 하나를 받습니다. 자리 번호는 `plugins/KrideBlocks/plots.properties` 에 남고 바뀌지 않습니다.
- 자리 하나는 칸 8개 x 5줄(40칸)이고, 칸 하나에 블록 하나(가로 · 세로 · 높이 16칸 이하)가 섭니다.
- 순서는 받은 블록(받은 순서) 다음에 사진 블록(새것부터)입니다. 40칸을 넘는 블록은 세우지 않고 알려 줍니다.
- 받은 방법은 받침으로 구분합니다: 현장에서 위치로 확인(매끄러운 석영) / 방문 체크(매끄러운 돌) / 사진 블록(밝은 회색 콘크리트). `config.yml` 에서 바꿀 수 있습니다.
- 전시 월드에서는 운영자(`kride.build` 권한)만 블록을 놓거나 부술 수 있습니다.

## 설치

필요한 것: Paper 1.21.4 서버, Java 21, 그리고 KRIDE 서버에 넣은 것과 같은 열쇠.

```bash
./gradlew build
```

`build/libs/kride-minecraft-plugin-0.1.0.jar` 를 서버의 `plugins/` 폴더에 넣고 서버를 한 번 켰다 끄면 `plugins/KrideBlocks/config.yml` 이 생깁니다. 아래 두 값을 채우고 다시 켭니다.

| 값 | 뜻 |
|---|---|
| `api-base-url` | KRIDE 웹 주소 (끝에 `/` 없이) |
| `api-token` | KRIDE 서버의 `KRIDE_MINECRAFT_SERVER_TOKEN` 과 같은 값. 남에게 보여 주지 않습니다 |
| `world` | 블록을 세우는 월드 이름. 없으면 평평한 월드를 새로 만듭니다 (기본 `kride`) |
| `base-y` | 받침이 깔리는 높이 (기본 -60, 평평한 월드의 땅 바로 위) |
| `blocks-per-tick` | 한 번에 놓는 블록 수 (기본 4000). 서버가 버벅이면 줄입니다 |

KRIDE 쪽에서는 서버에 `KRIDE_MINECRAFT_SERVER_TOKEN`(같은 열쇠)과 `KRIDE_MINECRAFT_SERVER_ADDRESS`(플레이어에게 안내할 이 서버의 주소)를 넣어야 웹에 "마인크래프트 연결" 칸이 나타납니다.

## KRIDE 서버와 주고받는 것

| 주소 | 언제 | 보내는 것 | 받는 것 |
|---|---|---|---|
| `POST /api/v1/game/minecraft/link` | `/kride 코드` | 코드, 게임 계정 번호 · 이름, 열쇠 | 이어졌는지 |
| `GET /api/v1/game/minecraft/players/{uuid}/blocks` | 접속할 때, `/kride` | 게임 계정 번호, 열쇠 | 받은 블록(번호)과 사진 블록(모양) |
| `GET /api/kride/minecraft/catalog` | 5분에 한 번 | 없음 | 도감 블록의 모양, 색 대응표 |

이 서버는 KRIDE 계정 번호나 이름을 받지 않고 저장하지도 않습니다. 저장하는 것은 게임 계정 번호와 자리 번호뿐입니다.

## 코드 구조

- `dev.kride.minecraft.core` : 마인크래프트 없이 도는 계산. 답 읽기(`KrideJson`), 색 고르기(`Catalog`), 자리 계산(`PlotLayout`), 놓을 블록 목록(`BuildPlan`), 서버 호출(`HttpKrideBackend`), 자리 번호 파일(`PlotRegistry`).
- `dev.kride.minecraft.paper` : 서버에 붙는 부분. 명령어 · 접속 · 보호(`KridePlugin`), 틱마다 조금씩 블록 놓기(`PlotBuilder`).

## 시험

```bash
./gradlew test
```

- `CoreTest` : 답 읽기, 색 고르기, 자리 계산, 놓을 블록 목록, 자리 번호 파일
- `HttpKrideBackendTest` : 이 컴퓨터에 작은 서버를 띄워 실제 HTTP 로 주고받기
- `KridePluginTest` : 흉내 낸 마인크래프트 서버(MockBukkit)에 플러그인을 올려 명령어부터 블록이 놓이는 것까지

## 아직 확인하지 못한 것

- 실제 Paper 서버에서 돌려 보지 않았습니다. 흉내 낸 서버와 흉내 낸 KRIDE 서버로만 확인했습니다.
- 색 대응표의 색 값은 눈대중입니다. 게임 화면을 보며 KRIDE 웹(`lib/blocks/minecraftPalette.ts`)에서 다듬어야 합니다.
- 블록의 앞뒤 방향(이름표 쪽이 앞)이 웹에서 보던 것과 같은지는 게임에서 봐야 합니다.
- 사람이 많을 때의 성능, 자리 줄이 길어졌을 때의 이동 편의는 다루지 않았습니다.
