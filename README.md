# InuFleet Backend

현장에서 운용되는 청소 로봇의 운영 데이터를 수집·분석하고, AI 리포트 자동 생성과 RAG 기반 챗봇으로 의사결정 지원 및 CS 응대를 자동화하는 플랫폼의 백엔드 서버.
<br>
<br>
## 프로젝트 데모
![프로젝트 데모1](./docs/inufleet1.gif)
![프로젝트 데모2](./docs/inufleet2.gif)
<br>

## 기술 스택

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.4.2-6DB33F?style=flat&logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI-1.1.1-6DB33F?style=flat&logo=spring&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-JWT-6DB33F?style=flat&logo=springsecurity&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-316192?style=flat&logo=postgresql&logoColor=white)
![pgvector](https://img.shields.io/badge/pgvector-extension-4169E1?style=flat)
![Gemini](https://img.shields.io/badge/Gemini_2.5_Flash-4285F4?style=flat&logo=google&logoColor=white)
![React](https://img.shields.io/badge/React-TypeScript-61DAFB?style=flat&logo=react&logoColor=black)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat&logo=docker&logoColor=white)
![Jenkins](https://img.shields.io/badge/Jenkins-D24939?style=flat&logo=jenkins&logoColor=white)

## 시스템 아키텍처
![아키텍처](./docs/architecture.PNG)
---
## 주요 기능

- **AI 리포트 자동 생성** — 자연어 요청을 Spring AI `@Tool` 기반 다단계 Tool Chain(매장 식별 → 기간 해석 → 데이터 조회 → 인사이트 생성)으로 처리해 운영 리포트를 자동 생성
- **RAG 기반 CS 챗봇** — 업로드된 운영 매뉴얼·정책 문서를 pgvector에 임베딩하고, 질의마다 Top-K 유사도 검색 결과를 컨텍스트로 주입해 hallucination을 최소화한 자동 응답
- **SSE 실시간 스트리밍** — `ChatClient.stream()`의 Flux를 `@Async` 스레드에서 소비하고 `SseEmitter`로 토큰 단위 전송, 메인 스레드 블로킹 없이 응답
- **로봇·매장 데이터 동기화** — Pudu 로봇 플랫폼 API(HMAC-SHA1 인증)와 `@Scheduled` 주기 동기화로 로봇 상태·배터리·운영 리포트를 자동 수집
- **문서 임베딩 파이프라인** — Apache Tika로 PDF·Word·Excel·PPT 파싱 → Token 기반 청킹(chunk=800) → Gemini Embedding 001(3072d) 변환 → pgvector 저장을 단일 파이프라인으로 처리
- **JWT 인증·인가** — Spring Security 기반 Stateless JWT(HS256) 인증, 역할(ADMIN/USER)에 따른 API 접근 제어
