<div align="center">
  <img src="src/main/resources/static/images/andre.png" alt="Andre 캐릭터" width="150" />
  <h1>Andre | Personal AI</h1>
  <p><strong>대화의 맥락을 이해하고, 나를 기억하는 로컬 AI 비서</strong></p>
  <p>Spring Boot와 Ollama를 활용한 개인 맞춤형 AI 챗봇</p>
  <img src="https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/Ollama-Local%20LLM-333333?style=flat-square" alt="Ollama" />
  <img src="https://img.shields.io/badge/JavaScript-Vanilla-F7DF1E?style=flat-square&logo=javascript&logoColor=black" alt="JavaScript" />
  <img src="https://img.shields.io/badge/Gradle-Build-02303A?style=flat-square&logo=gradle&logoColor=white" alt="Gradle" />
</div>

---

## 01. 프로젝트 소개

**Andre(안드레)**는 외부 상용 AI API에 의존하지 않고, 개인 PC에서 실행되는 언어 모델을 통해 일상 대화와 프로그래밍 학습을 지원하는 개인 AI 비서입니다.

단순히 질문에 답하는 챗봇을 넘어 이전 대화의 맥락을 참고하고, 사용자가 알려준 정보를 기억하여 새로운 대화에서도 활용할 수 있도록 설계했습니다. 대화 생성과 기억 처리를 분리하고, 질문과 관련된 기억을 선별하여 AI에 전달하는 구조를 구현했습니다.

| 구분 | 내용 |
| --- | --- |
| 프로젝트 유형 | 개인 프로젝트 · 로컬 AI 웹 애플리케이션 |
| 개발 범위 | 프론트엔드, 백엔드, LLM 연동, 기억 관리, 테스트 |
| 주요 기술 | Spring Boot, Java, Ollama, Qwen, JavaScript |
| 데이터 저장 | 브라우저 LocalStorage (별도 DB 미사용) |
| 실행 환경 | 로컬 PC · `http://localhost:8081` |

## 02. 개발 목적

AI 서비스를 사용하는 것에서 나아가, 웹 애플리케이션과 언어 모델이 어떤 방식으로 연결되고 사용자 정보를 활용하는지 직접 구현하며 이해하고자 했습니다.

- **LLM 연동 구조 이해:** Spring Boot에서 로컬 모델로 HTTP 요청을 전송하고 응답을 처리합니다.
- **대화 맥락 유지:** 독립적인 API 요청에서도 이전 대화를 참고할 수 있도록 메시지 이력을 구성합니다.
- **개인화된 기억 구현:** 사용자에 관한 정보를 추출, 저장, 검색하고 새로운 대화에서도 활용합니다.
- **데이터 관리 및 안정성:** 로컬 저장 구조와 오류 처리, 기억 삭제 및 검증 로직을 통해 신뢰할 수 있는 동작을 지향합니다.

## 03. 주요 기능

| 기능 | 상세 구현 내용 |
| --- | --- |
| AI 채팅 | 일상 대화, 개발 개념 설명, 코드 및 오류 해결 관련 질의응답 |
| 실시간 응답 | NDJSON 스트리밍으로 생성 중인 답변을 순차적으로 출력 |
| 대화 맥락 유지 | 최근 메시지 최대 20개를 현재 질문과 함께 전달 |
| 대화 기록 관리 | 새 채팅, 기존 대화 조회, 개별 삭제 및 전체 삭제 |
| 명시적 기억 저장 | `기억해줘 나는 Java를 공부하고 있어.`와 같은 요청을 기억으로 저장 |
| 자동 기억 추출 | 일반 대화에서 장기간 유용한 사용자 사실을 모델로 추출하여 저장 |
| 관련 기억 검색 | 한국어 조사 제거 및 키워드 일치 점수로 현재 질문에 필요한 기억 선별 |
| 과거 채팅 분석 | 기존 사용자 메시지를 분석하여 기억 후보를 제안하고 승인 후 추가 |
| 중복 기억 정리 | 유사한 기억을 통합한 정리안을 비교하고 승인 후 적용 |
| 기억 관리 | 저장된 기억 조회, 직접 추가 및 개별 삭제 |
| 연결 상태 확인 | Ollama 서버 및 채팅·기억 모델 설치 여부를 각각 확인 |
| 사용자 편의 기능 | 다크/라이트 모드, 답변 복사, 자동 스크롤, 반응형 채팅 UI |

## 04. 서비스 화면

Andre를 실제 실행한 화면입니다. 다크 모드의 채팅 인터페이스와 AI 응답 생성 상태, 설정 및 기억 관리 화면을 확인할 수 있습니다.

### 4-1. 메인 화면

<div align="center">
  <img src="docs/images/main.png" alt="Andre 메인 화면 및 채팅 입력창" width="650" />
</div>

- Andre 캐릭터와 환영 문구를 중심으로 구성한 채팅 시작 화면
- 추천 질문을 통한 대화 시작 및 직접 질문 입력
- 새 대화, 설정, 대화 목록 접근 기능 제공

### 4-2. AI 답변 생성 대기 화면

<div align="center">
  <img src="docs/images/chat-loading.png" alt="AI 답변 생성 대기 안내" width="740" />
</div>

사용자가 질문을 전송하면 답변이 생성되기 전까지 `Andre가 답변을 생각하고 있어요...`라는 안내를 표시하여 요청이 처리 중임을 알립니다.

### 4-3. AI 채팅 응답 화면

<div align="center">
  <img src="docs/images/chat-response.png" alt="Andre의 응원 메시지 답변과 답변 복사 버튼" width="740" />
</div>

- Spring Boot API와 Ollama를 연동하여 사용자의 질문에 응답
- 스트리밍 방식으로 답변을 순차적으로 출력하도록 구현
- 생성된 답변을 복사할 수 있는 기능 제공

### 4-4. 설정 및 기억 관리 화면

<div align="center">
  <img src="docs/images/settings-memory.png" alt="AI 연결 상태, 화면 테마, 대화 기록 및 기억 관리 설정" width="720" />
</div>

| 관리 항목 | 제공 기능 |
| --- | --- |
| AI 연결 | API 주소 확인 및 모델 연결 상태 확인 |
| 화면 테마 | 다크 모드 및 라이트 모드 전환 |
| 대화 기록 | 브라우저에 저장된 대화 기록 전체 삭제 |
| 기억 관리 | 과거 채팅 분석, 중복 기억 정리, 기억 직접 추가 및 개별 삭제 |

> 위 이미지는 실제 실행 화면을 캡처한 것입니다. 설정 화면은 저장된 기억이 없는 상태이며, 정적 캡처만으로 스트리밍 속도나 기억 추출 정확도를 검증할 수는 없습니다.

## 05. 기술 스택

| 영역 | 기술 및 역할 |
| --- | --- |
| Frontend | HTML5, CSS3, Vanilla JavaScript — 채팅 UI 및 상태 관리 |
| Backend | Java 17, Spring Boot 4.1.2, Spring MVC — REST API 및 비즈니스 로직 |
| AI Engine | Ollama — 로컬 LLM 실행 및 API 제공 |
| AI Model | `qwen3:8b` (대화), `qwen3.5:4b` (기억 처리) — 기본 설정 기준 |
| Communication | REST API, Spring RestClient, JSON, NDJSON Streaming |
| Storage | LocalStorage — 대화 기록, 공통 기억, 테마 설정 |
| Build & Test | Gradle Wrapper, JUnit, Spring MockMvc, 모의 HTTP 서버 |

> 모델은 환경 변수로 변경할 수 있습니다. 저장소의 `ollama/Modelfile`은 별도로 `qwen3:4b`를 기반으로 작성되어 있으며 기본 실행에 필수는 아닙니다.

## 06. 시스템 아키텍처

```mermaid
flowchart LR
    U[사용자] --> UI[웹 채팅 UI]
    UI <-->|대화 기록 및 기억| LS[(LocalStorage)]
    UI -->|질문·이력·기억| CC[ChatController]
    UI -->|기억 추출·정리| MC[MemoryController]
    subgraph Spring Boot
      CC --> CS[OllamaService]
      MC --> MS[MemoryExtractService]
      CS --> OC[OllamaClient]
      MS --> OC
    end
    OC <-->|HTTP / JSON / NDJSON| OL[Ollama]
    OL --> CM[채팅 모델]
    OL --> MM[기억 처리 모델]
    CC -->|스트리밍 응답| UI
    MC -->|기억 후보| UI
```

Spring Boot가 브라우저와 Ollama 사이의 중간 계층 역할을 수행합니다. 브라우저는 대화 기록과 기억을 보관하고, 백엔드는 전달받은 데이터를 바탕으로 프롬프트를 구성하여 모델에 요청합니다.

### 대화 처리 흐름

```mermaid
sequenceDiagram
    actor U as 사용자
    participant B as 브라우저
    participant S as Spring Boot
    participant O as Ollama
    U->>B: 질문 입력
    B->>S: 질문 + 최근 대화 + 저장된 기억
    S->>S: 관련 기억 선별 및 프롬프트 구성
    S->>O: 채팅 모델 호출
    loop 답변 생성
        O-->>S: 응답 조각
        S-->>B: NDJSON 이벤트
        B-->>U: 실시간 답변 표시
    end
    B->>B: 완성된 대화 기록 저장
    opt 일반 대화에서 기억 추출이 필요한 경우
        B->>S: 사용자 메시지와 기존 기억 전달
        S->>O: 기억 처리 모델 호출
        O-->>S: 기억 추출 결과
        S-->>B: 검증된 형식의 기억 후보
        B->>B: 중복 확인 후 기억 저장
    end
```

## 07. 핵심 구현 및 기술적 개선

### 7-1. 대화 맥락과 장기 기억 분리

LLM은 독립적인 API 요청만으로 이전 대화를 자동으로 기억하지 않습니다. 이를 보완하기 위해 현재 채팅의 최근 메시지와 채팅 간 공유되는 사용자 기억을 별도로 관리했습니다.

| 구분 | 최근 대화 | 공통 기억 |
| --- | --- | --- |
| 역할 | 현재 채팅의 문맥 유지 | 다른 채팅에서도 사용자 정보 활용 |
| 저장 위치 | LocalStorage | LocalStorage |
| 모델 전달 | 최근 최대 20개 메시지 | 질문에 관련된 기억 중심으로 선별 |

예를 들어 사용자가 `기억해줘 나는 딸기를 좋아해.`라고 말하면 해당 내용이 공통 기억에 저장됩니다. 이후 새 채팅에서 `내가 좋아하는 과일은?`이라고 물으면 관련 기억을 모델에 전달하여 답변의 근거로 활용합니다.

### 7-2. 키워드 기반 관련 기억 검색

모든 기억을 매번 프롬프트에 포함하면 불필요한 정보가 답변에 섞일 수 있습니다. 이를 줄이기 위해 다음과 같은 규칙 기반 검색을 적용했습니다.

1. 질문과 기억을 정규화하고 단어 단위로 분리합니다.
2. 한국어 조사와 일부 공통 단어를 제거합니다.
3. 질문과 기억의 키워드 일치 개수를 계산합니다.
4. 일반 질문에는 일치하는 기억을 최대 10개 전달하고, 기억을 묻는 질문에는 최대 20개를 전달합니다.

사용자의 취향을 묻는 특정 질문에서 저장된 기억과 사용자 대화가 모두 없는 경우에는 모델을 호출하지 않고 모른다는 답변을 반환합니다. 이는 불필요한 호출과 근거 없는 추측을 줄이기 위한 제한적인 처리입니다.

> 벡터 데이터베이스나 임베딩을 사용하는 의미 기반 RAG는 아닙니다. 현재는 키워드와 규칙에 기반한 기억 검색 방식입니다.

### 7-3. 채팅 모델과 기억 처리 모델 분리

| 구분 | 채팅 모델 | 기억 처리 모델 |
| --- | --- | --- |
| 기본 모델 | `qwen3:8b` | `qwen3.5:4b` |
| 역할 | 일상 대화 및 개발 학습 지원 | 사실 추출 및 중복 기억 정리 |
| Temperature | 0.4 | 0.0 |
| 응답 방식 | 스트리밍 및 일반 응답 | 일반 응답, 지정 형식 검증 |

기억 처리에는 `FACT:` 또는 `NONE`의 출력 규칙을 적용했습니다. 응답 형식이 잘못되거나 길이 제한으로 중단된 결과는 오류로 처리하여 불완전한 기억이 그대로 저장되는 상황을 줄였습니다.

### 7-4. 실시간 스트리밍 응답

**기존의 일반 응답 방식:** 모델의 전체 답변이 완성될 때까지 사용자 화면에 내용이 표시되지 않습니다.

**스트리밍 방식:** Ollama의 NDJSON 응답을 Spring MVC의 `StreamingResponseBody`로 중계하고, 브라우저에서 `ReadableStream`과 `TextDecoderStream`을 활용하여 순차적으로 표시합니다.

```json
{"text":"안녕하세요!"}
{"text":" 무엇을 도와드릴까요?"}
{"done":true}
```

완료 이벤트와 답변 유효성을 확인하며, 앞부분의 `<think>` 태그로 감싸진 텍스트가 일반 답변으로 표시되지 않도록 처리했습니다. 채팅 모델에는 `keep_alive: 15m` 옵션을 적용해 반복 호출 시 모델 재로딩 부담을 줄이도록 구성했습니다.

### 7-5. 기억 데이터의 일관성 및 사용자 제어

- 자동 기억 추출을 Promise 큐로 순차 처리하여 중복 저장 가능성을 줄입니다.
- 기억 삭제 이후 늦게 도착한 자동 추출 결과가 삭제된 정보를 다시 저장하지 않도록 삭제 버전을 확인합니다.
- 과거 채팅 분석은 최대 40개의 중복 제거된 사용자 메시지를 대상으로 진행하고, 사용자의 승인을 받은 뒤 결과를 추가합니다.
- 중복 기억 정리는 기존 기억과 정리안을 비교하고 승인 후 적용하며, 처리 중 기억이 변경된 경우 덮어쓰지 않습니다.

### 7-6. 오류 처리 및 로컬 데이터 관리

- Ollama 연결 실패, 모델 미설치, 응답 시간 초과, 잘못된 JSON 및 불완전한 모델 응답을 구분하여 처리합니다.
- `@RestControllerAdvice`와 `ProblemDetail`로 일반 API 오류 응답을 구성합니다. 스트리밍 오류는 별도의 이벤트로 전달합니다.
- 대화 및 기억의 영구 저장을 별도 서버 DB가 아닌 브라우저 LocalStorage로 구성했습니다.
- Spring Boot의 바인딩 주소를 `127.0.0.1`로 설정하여 기본적으로 외부 네트워크 접근을 제한합니다.
- 메시지와 기억 표시에는 `textContent` 및 DOM 생성 방식을 사용하여 문자열을 HTML로 직접 삽입하지 않습니다.

> LocalStorage는 암호화된 보안 저장소가 아닙니다. 자동 기억 추출의 민감정보 제외 규칙 역시 프롬프트 기반으로, 민감정보 유출을 완전히 차단하는 보안 기능은 아닙니다. 수동 저장이나 사용자 메시지에도 민감정보를 입력하지 않는 것이 좋습니다.

## 08. API 명세

| Method | Endpoint | 설명 |
| --- | --- | --- |
| GET | `/hello` | Spring Boot 실행 확인 |
| GET | `/api/chat/status` | Ollama 및 두 모델의 준비 상태 확인 |
| POST | `/api/chat` | 일반 AI 응답 생성 |
| POST | `/api/chat/stream` | 실시간 NDJSON 응답 생성 |
| POST | `/api/memory/extract` | 사용자 메시지에서 기억 후보 추출 |
| POST | `/api/memory/organize` | 기존 기억 통합 및 정리안 반환 |

<details>
<summary>채팅 API 요청·응답 예시</summary>

`POST /api/chat`

```json
{
  "message": "내가 좋아하는 과일은?",
  "history": [],
  "memory": ["나는 딸기를 좋아해."]
}
```

응답 예시 (실제 문장은 모델에 따라 달라질 수 있음):

```json
{"answer": "딸기를 좋아한다고 말했어."}
```
</details>

<details>
<summary>기억 추출 API 요청·응답 예시</summary>

`POST /api/memory/extract`

```json
{
  "message": "나는 Java를 공부하고 있어.",
  "memory": []
}
```

응답 예시:

```json
{"facts": ["사용자는 Java를 공부하고 있다."]}
```

</details>

## 09. 프로젝트 구조

```text
personal-ai/
├── README.md
├── docs/
│   └── images/
│       ├── main.png
│       ├── chat-loading.png
│       ├── chat-response.png
│       └── settings-memory.png
├── ollama/
│   └── Modelfile
├── src/
│   ├── main/
│   │   ├── java/com/personal/ai/
│   │   │   ├── PersonalAiApplication.java
│   │   │   ├── controller/
│   │   │   │   ├── ChatController.java
│   │   │   │   ├── MemoryController.java
│   │   │   │   ├── HelloController.java
│   │   │   │   └── ApiExceptionHandler.java
│   │   │   └── service/
│   │   │       ├── OllamaClient.java
│   │   │       ├── OllamaService.java
│   │   │       └── MemoryExtractService.java
│   │   └── resources/
│   │       ├── application.properties
│   │       └── static/
│   │           ├── index.html
│   │           ├── css/style.css
│   │           ├── js/app.js
│   │           └── images/andre.png
│   └── test/java/com/personal/ai/
│       ├── ChatMemoryIntegrationTests.java
│       └── PersonalAiApplicationTests.java
├── build.gradle
├── settings.gradle
├── gradlew
└── gradlew.bat
```

## 10. 실행 방법

### 사전 준비

- Java 17 및 Gradle Wrapper 실행에 필요한 환경
- Ollama 설치 및 실행 ([공식 홈페이지](https://ollama.com/))
- 선택한 AI 모델을 실행할 수 있는 RAM 및 저장 공간

### 1. Ollama 실행 및 모델 다운로드

Ollama가 실행 중이지 않다면 터미널에서 실행합니다.

```bash
ollama serve
```

다른 터미널에서 기본 모델을 다운로드합니다.

```bash
ollama pull qwen3:8b
ollama pull qwen3.5:4b
ollama list
```

### 2. Spring Boot 실행

프로젝트를 다운로드 또는 클론한 후 프로젝트 루트에서 실행합니다.

**Windows PowerShell**

```powershell
.\gradlew.bat bootRun
```

**Git Bash / macOS / Linux**

```bash
./gradlew bootRun
```

### 3. 브라우저 접속

- 서비스 화면: `http://localhost:8081`
- 서버 확인: `http://localhost:8081/hello`
- 모델 연결 확인: `http://localhost:8081/api/chat/status`

### 4. 환경 설정

`src/main/resources/application.properties`에서 서버 및 모델 설정을 확인할 수 있습니다.

```properties
spring.application.name=personal-ai
server.port=8081
server.address=127.0.0.1
andre.ollama.url=${OLLAMA_URL:http://localhost:11434}
andre.ollama.chat-model=${OLLAMA_CHAT_MODEL:qwen3:8b}
andre.ollama.memory-model=${OLLAMA_MEMORY_MODEL:qwen3.5:4b}
andre.ollama.timeout=${OLLAMA_TIMEOUT:120s}
spring.mvc.async.request-timeout=${andre.ollama.timeout}
```

PC 성능에 맞춰 모델을 변경할 수 있습니다. 변경한 모델은 Ollama에 미리 다운로드해야 합니다. 응답 속도는 모델 크기, 하드웨어, 모델 로딩 여부 및 입력 길이에 따라 달라질 수 있습니다.

## 11. 테스트 및 검증

실제 Ollama 서버에 의존하지 않도록 모의 HTTP 서버와 MockMvc를 사용한 통합 테스트를 작성했습니다.

| 검증 항목 | 내용 |
| --- | --- |
| 연결 상태 | 대화 모델과 기억 모델의 준비 상태를 개별적으로 확인 |
| 기억 검색 | 한국어 조사 차이를 처리하고 관련 없는 기억 제외 |
| 사용자 취향 조회 | 카테고리 단어가 없는 기억도 명시적 취향 질문에서 후보로 제공 |
| 일반 질문 | 일반적인 선호 표현만으로 무관한 사용자 기억이 선택되지 않는지 검증 |
| 요청 오류 | 빈 질문과 모델 미설치 오류를 서로 다른 상태 코드로 처리 |
| 기억 처리 | 기억 없음과 길이 제한으로 중단된 응답을 구분 |
| 스트리밍 | 답변 조각 및 완료 이벤트 전달, 앞부분의 추론 텍스트 제외 |
| 근거 없는 취향 질문 | 사용자 정보가 없을 때 모델 호출 없이 응답 |
| 애플리케이션 | Spring Boot Context 로딩 확인 |

**첨부 프로젝트에 포함된 테스트 실행 결과 (2026-11-30):** 총 9건, 실패 0건, 오류 0건.

테스트 실행 명령:

```bash
./gradlew test
```

Windows PowerShell에서는 `.\gradlew.bat test`를 사용합니다. 결과는 `build/reports/tests/test/index.html`에서 확인할 수 있습니다.

> 위 결과는 저장소에 포함된 기존 테스트 산출물 기준입니다. 실제 LLM 답변 품질이나 최신 변경 사항의 모든 동작까지 보장하는 것은 아닙니다.

## 12. 현재 한계 및 향후 개선 방향

- [ ] 키워드 검색의 한계를 보완할 임베딩 기반 의미 검색 도입
- [ ] 기억 출처와 생성 날짜를 관리하고 추출 정확도 평가
- [ ] 모델별 응답 시간, 메모리 사용량 및 답변 품질 비교
- [ ] 입력 검증, 민감정보 필터링 및 프롬프트 인젝션 대응 강화
- [ ] 사용자 선택 기반 기억 내보내기 및 백업·복구 기능
- [ ] 외부 접근 기능을 확장할 경우 인증·인가 및 데이터 암호화 검토

현재는 개인 PC와 브라우저를 중심으로 동작하는 프로토타입입니다. 브라우저 저장소가 삭제되면 기록과 기억이 사라질 수 있으며, 모델의 응답 및 기억 추출은 오류 가능성이 있습니다.

## 13. 프로젝트를 통해 학습한 내용

- Spring Boot와 로컬 LLM 간 HTTP 통신 및 응답 처리 구조
- System Prompt, 사용자 메시지, 대화 이력, 기억을 결합하는 컨텍스트 구성
- 비동기 스트리밍과 브라우저의 실시간 화면 갱신
- AI의 기억과 데이터 저장소의 역할 차이, 관련 정보 검색 및 결과 검증
- 모델 장애를 고려한 예외 처리와 모의 서버 기반 테스트
- 로컬 AI 서비스의 개인정보 관리와 한계

---

<div align="center">
  <strong>Andre — Personal AI</strong><br />
  나를 이해하고 기억하는 개인 AI 비서를 향한 첫걸음.
</div>
