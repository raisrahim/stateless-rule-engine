# Rule API Contract

**Project Name:** `stateless-rule-engine`

A high-level REST API design for a stateless boolean decision engine, separated into **Rule Management** and **Fact Evaluation**.

---

## 1. Core Design Principles

* **Stateless Boolean Decision:** Every evaluation takes a rule definition and a set of input facts, returning a deterministic `true` or `false` decision.
* **No Versioning:** Each `ruleCode` represents a single active rule. Updating a rule via `PUT` replaces the existing definition immediately.
* **Self-Contained Rules:** Each condition declares its `field`, `dataType`, `operator`, and `value` inline inside the expression tree—no separate field catalog is required.
* **Single-Item Evaluation:** Evaluation processes one fact payload per request.
* **Deterministic by Request:** Callers may pin the evaluation instant via `evaluatedAt`, so relative-time conditions (`NOW`, `TODAY`) produce stable, replayable results.

---

## 2. API Endpoints

| Area | Method | Endpoint | Purpose | Status Codes |
| :--- | :--- | :--- | :--- | :--- |
| **Management** | `PUT` | `/api/v1/rules/{ruleCode}` | Create or overwrite a rule | `200`, `400` |
| **Management** | `GET` | `/api/v1/rules` | List all rules | `200` |
| **Management** | `GET` | `/api/v1/rules/{ruleCode}` | Get a rule definition | `200`, `404` |
| **Management** | `DELETE` | `/api/v1/rules/{ruleCode}` | Delete a rule | `204`, `404` |
| **Evaluation** | `POST` | `/api/v1/evaluations` | Evaluate facts against a rule | `200`, `400`, `404` |

> **Why `/evaluations` instead of `/evaluate`?**  
> The response returns an `evaluationId`, which means an evaluation is a **resource**. Creating a resource via `POST` to `/api/v1/evaluations` is textbook REST. The `ruleCode` is included in the request payload because evaluation identifies the target rule explicitly.

---

## 3. Rule Structure & Rules

### Rule Properties
* **`name`** *(string, required)*: Human-readable rule name.
* **`missingValuePolicy`** *(enum, optional, default `FAIL_CLOSED`)*:
  * `FAIL_CLOSED`: A condition evaluates to `false` when its target field is missing or `null`.
  * `FAIL_OPEN`: A condition evaluates to `true` when its target field is missing or `null`.
  * *Type Safety:* If a fact is provided with an incompatible runtime type (e.g., text instead of a number), the condition always evaluates to `false` regardless of `missingValuePolicy`.
* **`expression`** *(object, required)*: Root rule node (a logical group or a single condition).

### Supported Data Types & Operators

* **Data Types (`dataType`):** `STRING`, `NUMBER`, `BOOLEAN`, `DATE`, `DATETIME`
* **Logical Operators (`logicalOperator`):** `AND`, `OR`

| Comparison Operator | Allowed `dataType` | Expected `value` |
| :--- | :--- | :--- |
| `EQUALS`, `NOT_EQUALS` | `STRING`, `NUMBER`, `BOOLEAN`, `DATE`, `DATETIME` | Single value matching `dataType` |
| `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL` | `NUMBER`, `DATE`, `DATETIME` | Comparable value of `dataType` |
| `STARTS_WITH`, `ENDS_WITH`, `CONTAINS` | `STRING` | String |
| `IN` | `STRING`, `NUMBER`, `DATE`, `DATETIME` | Non-empty list of literals matching `dataType` |
| `BETWEEN` | `NUMBER`, `DATE`, `DATETIME` | Two-element `[start, end]` array (inclusive) |

### Date/Time Semantics

* `DATE` uses `YYYY-MM-DD` (no timezone).
* `DATETIME` uses ISO 8601 **with an explicit timezone offset** (`Z` or `±HH:MM`). Missing offset → `400`.
* Fractional seconds are allowed but compared at full precision.
* `DATETIME` comparisons normalize both sides to UTC. `DATE` comparisons are on calendar date.
* Values may be a literal string **or** a relative-time directive (see below).

### Relative Time Directives

A `DATE` or `DATETIME` value may be a directive object:

```json
{ "relativeTo": "NOW" | "TODAY", "offset": "<ISO 8601 duration>" }
```

* `NOW` — the evaluation instant (from `evaluatedAt`, or server time if omitted).
* `TODAY` — 00:00:00 of the evaluation day, in the evaluation timezone.
* `offset` — ISO 8601 duration (e.g., `P90D`, `-P90D`, `PT24H`, `P1M`). Defaults to `P0D`.
* Not allowed inside `IN` arrays or for non-date `dataType`s → `400`.

**Examples:**

| Business intent | Condition fragment |
| :--- | :--- |
| Risk accepted in last 90 days | `"value": {"relativeTo": "NOW", "offset": "-P90D"}`, `"operator": "GREATER_THAN_OR_EQUAL"` |
| Certificate valid for ≥ 7 more days | `"value": {"relativeTo": "NOW", "offset": "P7D"}`, `"operator": "LESS_THAN_OR_EQUAL"` (on `expiry`) |
| Test completed today or later | `"value": {"relativeTo": "TODAY"}`, `"operator": "GREATER_THAN_OR_EQUAL"` |

### Validation Rules (`400 Bad Request`)

* Every condition must use a valid `dataType` and a compatible `operator`.
* The condition `value` must match the declared `dataType`.
* `DATETIME` literals must include a timezone offset (`400 Bad Request`).
* Relative-time directives are only valid when `dataType` is `DATE` or `DATETIME`, and are not allowed inside `IN`.
* `BETWEEN` requires a two-element array whose elements match `dataType`. For literal values, the first value must be less than the second. Relative-time bounds are resolved at evaluation time and are not statically ordered.
* If the same `field` appears more than once in a rule, all conditions referencing it must declare the same `dataType`.

---

## 4. Request & Response Contracts

### Create or Update a Rule
`PUT /api/v1/rules/{ruleCode}`

* **Request:**
```json
{
  "name": "Internal Engineering Portal Access",
  "missingValuePolicy": "FAIL_CLOSED",
  "expression": {
    "logicalOperator": "AND",
    "conditions": [
      {
        "field": "user.isActive",
        "dataType": "BOOLEAN",
        "operator": "EQUALS",
        "value": true
      },
      {
        "field": "user.email",
        "dataType": "STRING",
        "operator": "ENDS_WITH",
        "value": "@company.com"
      },
      {
        "field": "user.certificateExpiresAt",
        "dataType": "DATETIME",
        "operator": "GREATER_THAN_OR_EQUAL",
        "value": { "relativeTo": "NOW", "offset": "P7D" }
      },
      {
        "logicalOperator": "OR",
        "conditions": [
          {
            "field": "user.role",
            "dataType": "STRING",
            "operator": "IN",
            "value": ["ADMIN", "SECURITY_OFFICER"]
          },
          {
            "field": "user.ipAddress",
            "dataType": "STRING",
            "operator": "STARTS_WITH",
            "value": "10.24."
          }
        ]
      }
    ]
  }
}
```

* **Response (`200 OK`):**
```json
{
  "ruleCode": "INTERNAL_PORTAL_ACCESS",
  "name": "Internal Engineering Portal Access",
  "missingValuePolicy": "FAIL_CLOSED",
  "expression": {
    "logicalOperator": "AND",
    "conditions": [
      {
        "field": "user.isActive",
        "dataType": "BOOLEAN",
        "operator": "EQUALS",
        "value": true
      },
      {
        "field": "user.email",
        "dataType": "STRING",
        "operator": "ENDS_WITH",
        "value": "@company.com"
      },
      {
        "field": "user.certificateExpiresAt",
        "dataType": "DATETIME",
        "operator": "GREATER_THAN_OR_EQUAL",
        "value": { "relativeTo": "NOW", "offset": "P7D" }
      },
      {
        "logicalOperator": "OR",
        "conditions": [
          {
            "field": "user.role",
            "dataType": "STRING",
            "operator": "IN",
            "value": ["ADMIN", "SECURITY_OFFICER"]
          },
          {
            "field": "user.ipAddress",
            "dataType": "STRING",
            "operator": "STARTS_WITH",
            "value": "10.24."
          }
        ]
      }
    ]
  },
  "updatedAt": "2026-12-13T05:36:00Z"
}
```

### List Rules
`GET /api/v1/rules`

* **Query parameters** *(optional)*:
  * `page`: Zero-based page index (default `0`).
  * `size`: Number of rules per page (default `10`, range `1`-`2000`).
  * Results are ordered by `ruleCode` ascending by default.

* **Response (`200 OK`):**
```json
{
  "rules": [
    {
      "ruleCode": "INTERNAL_PORTAL_ACCESS",
      "name": "Internal Engineering Portal Access",
      "missingValuePolicy": "FAIL_CLOSED",
      "updatedAt": "2026-12-13T05:36:00Z"
    }
  ],
  "page": {
    "number": 0,
    "size": 10,
    "totalElements": 1,
    "totalPages": 1
  }
}
```

### Get Rule
`GET /api/v1/rules/{ruleCode}`

* **Response (`200 OK`):** Same structure as the `PUT` response.

### Delete Rule
`DELETE /api/v1/rules/{ruleCode}`

* **Response:** `204 No Content`

### Evaluate Facts
`POST /api/v1/evaluations`

* **Request** *(supports nested objects or dot-notation keys)*:
```json
{
  "ruleCode": "INTERNAL_PORTAL_ACCESS",
  "facts": {
    "user": {
      "isActive": true,
      "email": "sara@company.com",
      "role": "ENGINEER",
      "ipAddress": "10.24.8.42",
      "certificateExpiresAt": "2026-12-20T00:00:00Z"
    }
  },
  "evaluatedAt": "2026-12-13T05:36:00Z"
}
```

* **`evaluatedAt`** *(string, optional)*: ISO 8601 instant with timezone. Anchors `NOW` and `TODAY` for relative-time directives. Defaults to server time in UTC.

* **Response (`200 OK`):**
```json
{
  "evaluationId": "evl_01JEYA3B8N2K4M7P9Q1R5T0W8X",
  "ruleCode": "INTERNAL_PORTAL_ACCESS",
  "result": true,
  "evaluatedAt": "2026-12-13T05:36:00Z"
}
```

> **Optional Debugging Aid:** Add `?explain=true` as a query parameter to receive an evaluation trace alongside the boolean result. This is intended for development and troubleshooting only.

---

## 5. Error Responses

Errors use Spring MVC's RFC 9457 Problem Details response, with an `errorCode` extension. For framework-handled errors, `errorCode` is the corresponding `HttpStatus` enum name (for example, `BAD_REQUEST` or `INTERNAL_SERVER_ERROR`).

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "...",
  "errorCode": "BAD_REQUEST"
}
```

Application-specific errors raised by the rule engine retain their specific error codes:

* **Invalid Rule Definition (`400 Bad Request`):**
```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Operator STARTS_WITH is not supported for field 'user.isActive' of type BOOLEAN",
  "errorCode": "RULE_VALIDATION_FAILED"
}
```

* **Invalid `DATETIME` literal (`400 Bad Request`):**
```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Field 'user.certificateExpiresAt' expects a timezone-aware ISO 8601 datetime (e.g. '2026-12-20T00:00:00Z')",
  "errorCode": "INVALID_DATETIME_FORMAT"
}
```

* **Rule Not Found (`404 Not Found`):**
```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Rule 'INTERNAL_PORTAL_ACCESS' does not exist",
  "errorCode": "RULE_NOT_FOUND"
}
```

All error responses use the standard Problem Details fields (`type`, `title`, `status`, `detail`, and optional `instance`), plus `errorCode`.

---

*This specification describes the Rule API for the `stateless-rule-engine` project.*
