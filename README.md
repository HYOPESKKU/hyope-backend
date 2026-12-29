## ERD 관계 요약

| 관계 | 카디널리티 |
|---|---|
| Guardian → Recipient | 1 : N (대표 보호자) |
| Guardian ↔ Recipient | N : M (`recipient_access`, 함께 돌보는 사람) |
| Recipient → CallSchedule | 1 : N |
| Recipient → CallLog | 1 : N |
| Recipient → Assessment | 1 : N |
| CallLog → EvidenceSentence | 1 : N |
| CallLog → Assessment | 1 : 0..1 (단방향) |
| Assessment → AdherenceRecord | 1 : N |

## 테이블 명세

### guardian (보호자)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| login_id | VARCHAR | UNIQUE | 로그인 ID |
| password_hash | VARCHAR | | 비밀번호 해시 |
| first_name | VARCHAR | | 이름 |
| last_name | VARCHAR | | 성 |
| birth_date | DATE | | 생년월일 |
| gender | ENUM | MALE, FEMALE | 성별 |
| phone_number | VARCHAR | | 전화번호 |
| email | VARCHAR | | 이메일 |
| created_at | DATETIME | | 생성일시 |

### recipient (피보호자)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| guardian_id | BIGINT | FK → guardian.id (N:1) | 보호자 |
| first_name | VARCHAR | | 이름 |
| last_name | VARCHAR | | 성 |
| birth_date | DATE | | 생년월일 |
| gender | ENUM | MALE, FEMALE | 성별 |
| phone_number | VARCHAR | | 전화번호 |
| relation_to_guardian | ENUM | CHILD, PARENT, SPOUSE... | 보호자와의 관계 |
| created_at | DATETIME | | 생성일시 |

### recipient_access (피보호자에 연결된 사람)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| recipient_id | BIGINT | FK → recipient.id, (recipient_id, guardian_id) UNIQUE | 피보호자 |
| guardian_id | BIGINT | FK → guardian.id | 연결된 사용자 |
| created_at | DATETIME | | 생성일시 |

대표 보호자(`recipient.guardian_id`)는 이 표에 없어도 접근할 수 있다. 연결된 사람은 조회, 수정, 전화 걸기를 할 수 있고, 피보호자 삭제는 대표 보호자만 할 수 있다.

### org_invite (기관 가입 초대)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| code_hash | VARCHAR(64) | UNIQUE, NOT NULL | 초대 코드의 SHA-256 |
| expires_at | DATETIME | NOT NULL | 만료 시각 (발급 후 7일) |
| used_at | DATETIME | | 사용 시각 (한 번만 사용 가능) |

### call_schedule (전화 일정)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| recipient_id | BIGINT | FK → recipient.id (N:1) | 피보호자 |
| scheduled_time | TIME | | 예약 시간 |
| is_active | BOOLEAN | | 활성 여부 |
| created_at | DATETIME | | 생성일시 |

### call_log (전화 기록)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| recipient_id | BIGINT | FK → recipient.id (N:1) | 피보호자 |
| started_at | DATETIME | | 통화 시작 시각 |
| ended_at | DATETIME | | 통화 종료 시각 |
| duration_sec | INT | | 통화 시간(초) |
| status | ENUM | COMPLETED, FAILED, MISSED | 통화 상태 |

### evidence_sentence (판단 근거 문장)

대화 전체는 저장하지 않는다. 이 표의 문장은 가족용 응답에 넣지 않고, `GET /internal/evidence-sentences`로만 볼 수 있다.

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| call_log_id | BIGINT | FK → call_log.id (N:1) | 전화 기록 |
| kind | ENUM | GENERAL, CRISIS, ABUSE | 종류. 보관 기간은 30일, 90일, 90일 |
| category | VARCHAR | | 영역 |
| sentence | TEXT | | 어르신이 하신 말 |
| said_at | DATETIME | | 말한 시각 |
| created_at | DATETIME | | 저장 시각 (보관 기간의 기준) |

### evidence_view (근거 문장 열람 기록)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| call_log_id | BIGINT | | 열람한 전화 기록 |
| viewer | VARCHAR | | 본 사람 |
| reason | VARCHAR | | 본 이유 |
| viewed_at | DATETIME | | 본 시각 |

### assessment (평가)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| recipient_id | BIGINT | FK → recipient.id (N:1) | 피보호자 |
| call_log_id | BIGINT | FK → call_log.id, UNIQUE (1:0..1) | 평가 대상 전화 기록 |
| measured_at | DATETIME | | 측정 시각 |
| depression_score | FLOAT | | 우울 점수 |
| emotional_stability | FLOAT | | 감정 안정성 |
| health_risk | FLOAT | | 건강 위험도 |
| cognitive_score | FLOAT | | 인지 점수 |
| overall_risk | FLOAT | | 종합 위험도 |
| risk_level | ENUM | OBSERVE, CAUTION, WARNING, HIGH | 종합 위험도 |
| summary | TEXT | | 돌봄 대상자 상태 요약 |
| recommendation | TEXT | | 보호자 행동 권고 |

### adherence_record (식사/복약 이행 기록)

| 컬럼명 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| assessment_id | BIGINT | FK → assessment.id (N:1) | 평가 |
| adherence_type | ENUM | MEAL, MEDICATION | 이행 유형 |
| slot | ENUM | BREAKFAST, LUNCH, DINNER | 시간대 |
| is_needed | BOOLEAN | NOT NULL | 필요 여부 |
| is_done | BOOLEAN | NOT NULL | 완료 여부 |

## 접근 권한

- 어르신 번호나 기록 번호를 받는 API는 컨트롤러에 `@PreAuthorize("@access...")`를 붙인다. 연결되지 않은 사람과 없는 번호는 모두 403이다. 빠뜨리면 `OtherPeoplesDataTest`가 실패한다.
- 기관(`ORG_ADMIN`) 가입에는 `inviteCode`가 필요하다. 운영자가 다음처럼 발급한다. 코드는 발급할 때만 볼 수 있다.

```
curl -X POST -H "X-API-KEY: $INTERNAL_API_KEY" https://<백엔드 주소>/internal/org-invites
```

## ERD diagram

<img width="2207" height="815" alt="Untitled-4" src="https://github.com/user-attachments/assets/5a070afb-b964-45e3-bd9f-ad13691d399f" />

## 데이터 파이프라인

<img width="2720" height="2240" alt="hyope_pipeline_v7" src="https://github.com/user-attachments/assets/35743800-c729-490c-94f0-529d615213d7" />



