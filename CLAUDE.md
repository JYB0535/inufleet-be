# CLAUDE.md

이 파일은 Claude Code (claude.ai/code)가 이 저장소의 코드를 다룰 때 참고하는 안내 문서입니다.

## 빌드 및 실행 명령어

```bash
./gradlew build          # 프로젝트 빌드
./gradlew bootRun        # 애플리케이션 실행
./gradlew test           # 전체 테스트 실행
./gradlew clean build    # 클린 후 재빌드
```

Java 21 필수. Spring Boot 3.4.2 + Spring AI 1.1.1 + Gradle 기반.

## 인프라 의존성

- **PostgreSQL 16 + pgvector** localhost:5432 (데이터베이스: `inufleet`, 벡터 저장소 겸용)
- **Docker Compose**로 pgvector 컨테이너 구동

`docker-compose up` 명령으로 인프라 서비스를 시작합니다.

## 아키텍처

레스토랑 로봇 관리 및 AI 분석을 위한 Spring Boot 백엔드. 루트 패키지: `com.codehows.taelimbe`

### 도메인 모듈

각 모듈은 controller/dto/entity/repository/service 계층 구조를 따릅니다:

- **ai/** - Spring AI + Gemini를 활용한 AI 채팅(멀티턴 대화) 및 보고서 생성. SSE 스트리밍으로 실시간 응답. pgvector 벡터 검색 기반 RAG.
- **langchain/** - Spring AI 설정, 임베딩 모델(Gemini embedding-001, 3072차원), 텍스트 분할 전략, AI 도구 정의(`ReportTools`).
- **pudureport/** - 푸두 로봇 플랫폼에서 보고서 동기화. 과거 데이터 비동기 배치 처리.
- **robot/** - HMAC-SHA1 서명 요청을 통해 푸두 API에서 로봇 기기 정보 동기화 및 관리.
- **store/** - 업종별 매장 CRUD.
- **user/** - Spring Security 기반 JWT 인증(HS256). 무상태 세션, 역할 기반 접근 제어.
- **qna/** - 벡터 검색용 임베딩을 지원하는 Q&A 관리.
- **sync/** - `@Scheduled` 기반 정기 데이터 동기화 작업.
- **client/PuduAPIClient** - HMAC-SHA1 서명을 사용하는 푸두 플랫폼 외부 API 클라이언트.

### 주요 패턴

- **AI Tool Calling**: Spring AI `@Tool` 어노테이션 기반 도구 호출. 미호출 시 최대 3회 자동 재시도.
- **AI 채팅 RAG**: Spring AI VectorStore.similaritySearch() + ChatClient로 구현.
- **비동기 처리**: 도메인별 `ThreadPoolTaskExecutor` 설정(core:10, max:20, queue:50). 거부 정책은 `CallerRunsPolicy`.
- **파일 임베딩**: CSV(배치 30건) 및 PDF(배치 50건) 업로드 후 pgvector 임베딩으로 처리. 최대 업로드 크기: 100MB.
- **QueryDSL 5.1.0**으로 Spring Data JPA와 함께 동적 쿼리 구성.
- **Lombok** 전역 사용 (`@Getter`, `@Setter`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`). 수동 생성자/getter/setter 작성 금지 — Lombok 어노테이션으로 대체할 것.

### 환경 설정

- Gemini API 키는 `.env` 파일의 `GEMINI_API_KEY`로 설정 (Spring AI `spring.ai.google.genai.api-key` 프로퍼티에 바인딩)
- 소스 코드 내 주석은 한국어로 작성

## Lombok 활용 규칙

- **`@RequiredArgsConstructor` 필수**: `final` 필드 의존성 주입은 반드시 `@RequiredArgsConstructor`로 처리. 수동 생성자 작성 금지.
- **`@Qualifier`와 함께 쓸 때**: `lombok.config`에 `lombok.copyableAnnotations += org.springframework.beans.factory.annotation.Qualifier` 등록됨. `@Qualifier`를 필드에 선언하면 Lombok이 생성하는 생성자 파라미터에 자동 복사된다.
- **수동 작성 금지 목록**: getter (`@Getter`), setter (`@Setter`), 생성자 (`@RequiredArgsConstructor` / `@AllArgsConstructor`), 빌더 (`@Builder`), 로거 (`@Slf4j`) — 이미 어노테이션으로 커버되는 것은 직접 쓰지 않는다.

## 리포지토리 쿼리 컨벤션

### 쿼리 구현 방식 기준

| 복잡도 | 사용 방식 | 조건 |
|--------|---------|------|
| 단순 | **쿼리 메서드** | 조건 ≤2개, JOIN 없음, 단순 정렬/존재 확인 |
| 중간 | **@Query JPQL** | JOIN FETCH(N+1 해결), 집계, @Modifying DML, OR 조건 |
| 중간 | **@EntityGraph** | 단순 메서드 쿼리에 연관 엔티티 즉시로딩 추가 시 |
| 높음 | **@Query JPQL + countQuery** | 페이징 + COUNT 분리 최적화 |
| 동적 | **QueryDSL** | nullable 조건 3개 이상, 런타임 분기 (필요 시 도입) |
| 특수 | **Native SQL** | DB 전용 함수(pgvector similarity 등) 한정 |

> `@EntityGraph` vs `JOIN FETCH` 사용 기준
> - 메서드 쿼리 형태(`findBy...`) + 연관 즉시로딩 → `@EntityGraph`
> - 명시적 `@Query` JPQL에서 JOIN → `JOIN FETCH` (이미 쿼리 작성 중이므로 일관성)
> - 두 방식 혼용 금지: 동일 엔티티의 연관 로딩은 한 방식으로 통일

### 주석 컨벤션

모든 리포지토리 메서드 바로 위에 1줄 주석 필수:

```
// [태그] 메서드 목적 — 핵심 조건/동작 설명
```

**태그 목록**:

| 태그 | 사용 조건 |
|------|---------|
| `[쿼리메서드]` | Spring Data 메서드명 파생 쿼리 |
| `[JPQL]` | @Query JPQL, 단순 조건 |
| `[JPQL/JOIN]` | @Query + JOIN FETCH (N+1 해결) |
| `[JPQL/집계]` | @Query + COUNT·SUM·AVG·GROUP BY |
| `[JPQL/페이징]` | @Query + countQuery 분리 페이징 |
| `[Modifying]` | @Modifying @Query DML |
| `[EntityGraph]` | @EntityGraph 즉시로딩 |

**예시**:
```java
// [쿼리메서드] SN으로 로봇 단건 조회
Optional<Robot> findBySn(String sn);

// [JPQL/JOIN] 로그인 ID로 사용자 조회 — Store JOIN FETCH (N+1 방지)
@Query("SELECT u FROM User u JOIN FETCH u.store WHERE u.loginId = :loginId")
Optional<User> findByLoginIdWithStore(String loginId);

// [EntityGraph] 매장 소속 사용자 전체 조회 — Store 즉시로딩
@EntityGraph(attributePaths = {"store"})
List<User> findByStore_StoreId(Long storeId);

// [Modifying] 사용자 논리 삭제 — deleted=true, deletedAt 타임스탬프 기록
@Modifying
@Query("UPDATE User u SET u.deleted = true, u.deletedAt = CURRENT_TIMESTAMP WHERE u.id = :id")
void softDeleteById(Long id);
```

## 서비스 메서드 명명 컨벤션

| 규칙 | 설명 |
|------|------|
| **C1** | 단건 조회(없으면 예외) → `get*()` 허용 |
| **C2** | List/Page 반환 → 반드시 `find*()` + 복수형 명사 |
| **C3** | 전체 목록 → `findAll*()` |
| **C4** | 페이징 → `find*sPage()` |
| **C5** | 동사+목적어 순서 유지 (`deleteQuestion`, not `questionDelete`) |
| **C6** | 기존 필드/레코드 수정 → `update*()`, 신규 생성 → `create*()`/`save*()` |
| **C7** | `@Async` 어노테이션으로 비동기 표시; 동기 대응 메서드가 있는 경우에만 `Async`/`Blocking` 접미사 |
| **C8** | 구현 세부 사항(6개월, 숫자 등)은 메서드명에서 제거 |
| **C9** | 소프트 삭제도 `delete*()` (구현 숨김) |

**주요 예시:**
- `findReportsByStore()` — List 반환, 복수형 (C2)
- `findAllStoreReports()` — 전체 목록 (C3)
- `findReportsPage()` — 페이징 (C4)
- `deleteQuestion()` — 동사+목적어 순서 (C5)
- `updateDisplayAnswer()` — 필드 수정 (C6)
- `clearDisplayAnswer()` — 필드 null 초기화 (C6; delete는 엔티티 삭제 의미이므로 clear 사용)
- `syncAllStoresFullHistoricalAsync()` — 숫자(6Month) 제거 (C8)
