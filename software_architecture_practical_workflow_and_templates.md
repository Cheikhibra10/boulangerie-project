# Software Architecture --- Practical Project Workflow & Templates

 **Purpose:** A reusable working kit for taking a software project from
> problem discovery to architecture, implementation, deployment and
> evolution.
>
> **Source foundation:** *Architecture logicielle --- Guide de référence
> complet* (53 pages), based on the terminology and organization of
> *Fundamentals of Software Architecture*, 2nd edition. The source
> covers architecture fundamentals, quality attributes and trade-offs,
> architecture styles, patterns, modularity, distributed systems, ADRs,
> evolutionary architecture, C4/UML, engineering principles, data,
> security, deployment and observability.
>
> **Practical extensions:** The fill-in templates, suggested folder
> structure, review gates and example artifacts below turn those
> concepts into a repeatable project workflow. They are working
> templates, not claims that every field or technique appears in the
> source document.
>
> **How to use:** Copy this file into a project as
> `docs/architecture/ARCHITECTURE_WORKBOOK.md`. Complete only the
> sections relevant to the project. Write `N/A` when a topic does not
> apply and explain why for important omissions. Do not adopt every
> pattern or technology by default.

------------------------------------------------------------------------

# 1. The end-to-end workflow

Use this sequence as a default. Architecture is iterative: revisit
earlier decisions when requirements or evidence change.

  ---------------------------------------------------------------------------
  Step              Activity          Main output         Exit condition
  ----------------- ----------------- ------------------- -------------------
  1                 Understand the    Project brief       Problem, users and
                    problem                               outcomes are clear

  2                 Discover          Functional          Important needs are
                    requirements      requirements +      testable or
                                      quality scenarios   explicitly
                                                          unresolved

  3                 Identify          Constraints and     Major constraints
                    constraints and   risk register       and uncertainties
                    risks                                 are visible

  4                 Choose            Architecture        Style is justified
                    architecture      decision + ADR      by requirements and
                    style                                 trade-offs

  5                 Define system     C4                  Users, external
                    boundaries        context/container   systems and
                                      views               deployable units
                                                          are understood

  6                 Design modules    Module map +        Responsibilities,
                    and interactions  component view      contracts and
                                                          dependencies are
                                                          explicit

  7                 Design data       Data model +        Entities,
                                      ownership rules     relationships,
                                                          consistency and
                                                          transactions are
                                                          understood

  8                 Design security   Security and        Access, sensitive
                    and failure       resilience notes    data and failure
                    behavior                              paths are addressed

  9                 Define            Test strategy +     Critical behavior
                    verification      fitness functions   and architecture
                                                          constraints can be
                                                          checked

  10                Plan delivery and Deployment view +   Build, release,
                    operations        runbook             monitoring and
                                                          recovery are
                                                          planned

  11                Review and evolve ADR updates + debt  Decisions and
                                      backlog             documentation stay
                                                          aligned with the
                                                          system
  ---------------------------------------------------------------------------

## Architecture review gates

### Gate A --- Before implementation

-   [ ] Problem and business outcomes are explicit.
-   [ ] Main functional requirements are listed.
-   [ ] Important quality attributes have measurable scenarios.
-   [ ] Constraints, assumptions and risks are recorded.
-   [ ] Architecture style has a reasoned justification.
-   [ ] Main system boundaries are documented.

### Gate B --- Before production

-   [ ] Security and authorization rules are tested.
-   [ ] Data integrity and transaction boundaries are understood.
-   [ ] Failure and duplicate-operation behavior is addressed.
-   [ ] CI/CD and rollback approach are defined.
-   [ ] Logs, metrics, traces and alerts are considered.
-   [ ] Operational ownership and recovery steps are clear.

### Gate C --- During evolution

-   [ ] New requirements are checked against existing decisions.
-   [ ] ADRs are updated when decisions change.
-   [ ] Module boundaries remain valid.
-   [ ] Technical debt is visible and prioritized.
-   [ ] Architecture checks and documentation are current.

------------------------------------------------------------------------

# 2. Recommended documentation structure

Adapt this to the size of the project. A small application does not need
dozens of documents.

``` text
project/
├── README.md
├── docs/
│   ├── product/
│   │   ├── project-brief.md
│   │   ├── requirements.md
│   │   └── glossary.md
│   ├── architecture/
│   │   ├── README.md
│   │   ├── quality-attributes.md
│   │   ├── architecture-decisions/
│   │   │   ├── ADR-0001-architecture-style.md
│   │   │   └── ADR-0002-database.md
│   │   ├── diagrams/
│   │   │   ├── c4-context.mmd
│   │   │   ├── c4-container.mmd
│   │   │   ├── c4-components.mmd
│   │   │   ├── deployment.mmd
│   │   │   └── sequences/
│   │   ├── domain/
│   │   │   ├── domain-model.md
│   │   │   └── module-map.md
│   │   ├── data/
│   │   │   ├── data-model.md
│   │   │   └── data-ownership.md
│   │   ├── security/
│   │   │   └── security-design.md
│   │   ├── integration/
│   │   │   └── integration-contracts.md
│   │   ├── operations/
│   │   │   ├── deployment.md
│   │   │   └── runbook.md
│   │   ├── testing/
│   │   │   └── architecture-test-strategy.md
│   │   └── risks/
│   │       └── risk-register.md
│   └── decisions/
└── src/
```

**Keep it proportional:** For a small project, combine related
documents. The important thing is that decisions, requirements,
boundaries and operational expectations are discoverable.

------------------------------------------------------------------------

# 3. Template --- Project brief

Create `docs/product/project-brief.md`.

``` markdown
# Project Brief — [Project Name]

## 1. Overview
- Project name:
- Owner / team:
- Date:
- Status: Draft | Reviewed | Approved

## 2. Problem statement
What problem are we solving?
Who experiences this problem?
What happens if we do not solve it?

## 3. Goals
- Goal 1:
- Goal 2:
- Goal 3:

## 4. Non-goals
What is explicitly outside this project's scope?

## 5. Users and stakeholders
| Actor / stakeholder | Needs | Main interactions |
|---|---|---|
| | | |

## 6. Main capabilities
1.
2.
3.

## 7. Scope
### In scope
-

### Out of scope
-

## 8. Constraints
- Business:
- Technical:
- Legal / regulatory:
- Budget:
- Time:
- Team skills:
- Hosting / infrastructure:

## 9. Assumptions
| Assumption | Why it is assumed | How to validate |
|---|---|---|
| | | |

## 10. Success measures
| Measure | Target | How it will be measured |
|---|---|---|
| | | |

## 11. Open questions
| Question | Owner | Due date | Status |
|---|---|---|---|
| | | | |
```

### Example --- short problem statement

> A small retail business needs a reliable way to manage products,
> inventory and sales. Today, records are maintained manually, making it
> difficult to know available stock and reconcile sales. The application
> should centralize these operations and provide traceable records.

Do not choose the architecture in the problem statement. First describe
the problem and desired outcomes.

------------------------------------------------------------------------

# 4. Template --- Functional requirements and use cases

Create `docs/product/requirements.md`.

``` markdown
# Requirements — [Project Name]

## 1. Actors
| Actor | Description | Main goals |
|---|---|---|
| Administrator | | |
| Employee | | |
| Customer | | |
| External system | | |

## 2. Functional requirements
Use stable identifiers such as FR-001.

| ID | Requirement | Priority | Acceptance criteria |
|---|---|---|---|
| FR-001 | The user can register | Must | Valid registration creates an account |
| FR-002 | The user can sign in | Must | Valid credentials establish a session |
| FR-003 | | | |

Priority: Must / Should / Could / Won't (for this release).

## 3. Use case
### UC-001 — [Use case name]
- Primary actor:
- Goal:
- Preconditions:
- Trigger:

#### Main flow
1.
2.
3.

#### Alternative flows
- A1:
- A2:

#### Failure flows
- E1:
- E2:

#### Postconditions
- Success:
- Failure:

## 4. Business rules
| ID | Rule | Owner / source |
|---|---|---|
| BR-001 | | |

## 5. Validation rules
| Field / operation | Rule | Error behavior |
|---|---|---|
| | | |

## 6. Open questions
-
```

### Requirement quality check

A useful requirement is: - Clear: one interpretation is intended. -
Necessary: it supports a real user or business need. - Verifiable: a
test or review can establish whether it is met. - Traceable: it has an
identifier and an owner or source. - Consistent: it does not contradict
another requirement.

------------------------------------------------------------------------

# 5. Template --- Quality attributes and measurable scenarios

Create `docs/architecture/quality-attributes.md`.

The source emphasizes that non-functional requirements are best
expressed as measurable quality scenarios. Avoid statements such as "the
application must be fast" without a measurement.

``` markdown
# Quality Attributes — [Project Name]

## 1. Priorities
Rank the most important attributes for this project.

| Rank | Attribute | Why it matters |
|---|---|---|
| 1 | Security | |
| 2 | Reliability | |
| 3 | Performance | |

Possible attributes:
Availability, reliability, scalability, elasticity, performance,
security, maintainability, testability, deployability,
interoperability, modularity, extensibility.

## 2. Quality scenarios
Use:
Source → Stimulus → Environment → Artifact → Response → Measure

### QA-001 — [Scenario name]
- Quality attribute:
- Source: Who or what triggers it?
- Stimulus: What happens?
- Environment: Under what conditions?
- Artifact: Which part of the system is affected?
- Response: What should the system do?
- Measure: How will success be measured?

### QA-002 — [Scenario name]
- Quality attribute:
- Source:
- Stimulus:
- Environment:
- Artifact:
- Response:
- Measure:

## 3. Trade-offs
| Decision / option | Expected benefit | Cost or risk | Evidence to validate |
|---|---|---|---|
| | | | |

## 4. Validation plan
| Scenario ID | Test / measurement | Target | Result |
|---|---|---|---|
| QA-001 | | | |
```

### Example --- performance scenario

-   Quality attribute: Performance.
-   Source: A customer.
-   Stimulus: Requests the product catalogue.
-   Environment: Normal peak traffic.
-   Artifact: Catalogue API.
-   Response: Returns a paginated result.
-   Measure: p95 response time below the target agreed by the team.

**Important:** A target such as 300 ms or 99.9% availability is an
example only. Determine realistic targets from actual user expectations,
workload and operating budget.

------------------------------------------------------------------------

# 6. Template --- Constraints and risk register

Create `docs/architecture/risks/risk-register.md`.

``` markdown
# Constraints and Risks

## 1. Constraints
| ID | Constraint | Type | Impact | Workaround / response |
|---|---|---|---|---|
| C-001 | | Business / Technical / Legal / Team / Budget | | |

## 2. Risks
| ID | Risk | Likelihood | Impact | Mitigation | Owner | Status |
|---|---|---|---|---|---|---|
| R-001 | | Low / Medium / High | Low / Medium / High | | | Open |

## 3. Assumptions to validate
| Assumption | Validation method | Result | Decision affected |
|---|---|---|---|
| | | | |
```

A risk is not the same as an issue: - Risk: something uncertain that may
happen. - Issue: something that has already happened and needs action.

------------------------------------------------------------------------

# 7. Template --- Architecture style evaluation

Create an ADR for the final choice. Use this worksheet to compare
candidates before deciding.

``` markdown
# Architecture Style Evaluation

## Project context
- Main business capabilities:
- Team size / experience:
- Expected workload:
- Deployment constraints:
- Most important quality attributes:

## Candidate styles

| Candidate | Why it may fit | Benefits | Costs / risks | Rejected? |
|---|---|---|---|---|
| Layered | | | | |
| Modular monolith | | | | |
| Microservices | | | | |
| Event-driven | | | | |
| Microkernel | | | | |
| Other | | | | |

## Decision
Selected style:

## Why it satisfies the requirements

## Why the alternatives were not selected

## Conditions that would make us reconsider
-
```

### Decision reminders from the source guide

  -----------------------------------------------------------------------
  Requirement                         Starting point to evaluate
  ----------------------------------- -----------------------------------
  Small application                   Layered architecture

  Growing business application        Modular monolith

  Strict module boundaries            Modular monolith / hexagonal

  Independent deployment              Microservices

  Asynchronous integration            Event-driven architecture

  Plugin extensibility                Microkernel

  High-volume distributed processing  Event-driven / distributed
                                      architecture

  Complex read/write workloads        CQRS

  Historical state reconstruction     Event Sourcing

  Gradual legacy replacement          Strangler Fig

  Distributed business transactions   Saga
  -----------------------------------------------------------------------

These are starting points, not automatic answers. For example, CQRS does
not require microservices, Kafka, two databases or Event Sourcing.

------------------------------------------------------------------------

# 8. Template --- Architecture Decision Record (ADR)

Create one file per significant decision, for example
`ADR-0001-architecture-style.md`.

``` markdown
# ADR-0001: [Short decision title]

- Status: Proposed | Accepted | Rejected | Superseded
- Date:
- Decision owner:
- Related requirements:
- Related ADRs:

## 1. Context
What problem are we solving?
What constraints and quality attributes matter?
Why must a decision be made?

## 2. Decision drivers
- Driver 1:
- Driver 2:
- Driver 3:

## 3. Options considered
### Option A — [Name]
Benefits:
Costs / risks:

### Option B — [Name]
Benefits:
Costs / risks:

### Option C — [Name]
Benefits:
Costs / risks:

## 4. Decision
We choose [option].

## 5. Rationale
Explain why this option best fits the project requirements.

## 6. Consequences
### Positive
-

### Negative / accepted trade-offs
-

### Risks and mitigations
-

## 7. Validation
How will we verify that this decision works?

## 8. Revisit conditions
What new evidence or requirement would justify reconsidering it?
```

### ADR rules

-   Write an ADR when a decision has meaningful long-term consequences.
-   Record alternatives, not only the selected technology.
-   Keep accepted ADRs; do not silently rewrite history.
-   When a decision is replaced, mark the old ADR as superseded and link
    the new one.
-   Avoid writing an ADR for every trivial implementation choice.

### Useful ADR topics

-   Architecture style.
-   Database technology.
-   Module boundaries.
-   Authentication and authorization approach.
-   Synchronous vs asynchronous integration.
-   Cache strategy.
-   Deployment model.
-   File/object storage.
-   Search technology.
-   Data consistency approach.

------------------------------------------------------------------------

# 9. Templates --- C4 architecture diagrams

The source guide presents four C4 levels: Context, Containers,
Components and Code. Start with Context and Containers. Add deeper views
only when they help explain an important part of the system.

## 9.1 C4 Level 1 --- System Context

**Question:** Who uses the system, and which external systems interact
with it?

Create `docs/architecture/diagrams/c4-context.mmd`.

``` mermaid
C4Context
    title System Context — [Project Name]

    Person(user, "End User", "Uses the application")
    Person(admin, "Administrator", "Manages the application")

    System(app, "Application", "Provides the core business capabilities")

    System_Ext(identity, "Identity Provider", "Authenticates users")
    System_Ext(email, "Email Provider", "Sends notifications")

    Rel(user, app, "Uses")
    Rel(admin, app, "Administers")
    Rel(app, identity, "Authenticates through")
    Rel(app, email, "Sends notifications through")
```

Replace example actors and external systems with actual project
participants. Do not include an external system merely because it is
fashionable.

## 9.2 C4 Level 2 --- Containers

**Question:** What are the major applications, deployable units and data
stores?

Create `docs/architecture/diagrams/c4-container.mmd`.

``` mermaid
C4Container
    title Container Diagram — [Project Name]

    Person(user, "End User")

    System_Boundary(system, "Application System") {
        Container(web, "Web Frontend", "React / Angular", "User interface")
        Container(api, "Backend API", "Spring Boot", "Business use cases")
        ContainerDb(db, "Database", "PostgreSQL", "Persistent application data")
    }

    System_Ext(identity, "Identity Provider", "Authentication")
    System_Ext(email, "Email Provider", "Notifications")

    Rel(user, web, "Uses", "HTTPS")
    Rel(web, api, "Calls", "REST / HTTPS")
    Rel(api, db, "Reads and writes", "SQL")
    Rel(api, identity, "Validates identity / tokens")
    Rel(api, email, "Sends notifications")
```

A container in C4 means a separately running or deployable
application/process or data store---not necessarily a Docker container.

## 9.3 C4 Level 3 --- Components

**Question:** How is one important container internally structured?

Create `docs/architecture/diagrams/c4-components.mmd`.

``` mermaid
C4Component
    title Component Diagram — Backend API

    Container_Boundary(api, "Backend API — Spring Boot") {
        Component(controller, "Order Controller", "REST Controller", "Receives HTTP requests")
        Component(usecase, "Order Service", "Application Service", "Coordinates order use cases")
        Component(domain, "Order Domain", "Domain Model", "Protects business rules")
        Component(port, "Order Repository", "Port / Interface", "Defines persistence operations")
        Component(adapter, "JPA Adapter", "Repository Adapter", "Implements persistence")
    }

    ContainerDb(db, "Database", "PostgreSQL", "Stores orders")

    Rel(controller, usecase, "Invokes")
    Rel(usecase, domain, "Uses")
    Rel(usecase, port, "Depends on")
    Rel(adapter, port, "Implements")
    Rel(adapter, db, "Reads / writes")
```

Use the actual design. In a layered design, the relationships may
differ; do not force a hexagonal structure if the project has not chosen
it.

## 9.4 C4 Level 4 --- Code

The source guide identifies a code-level view as the fourth C4 level. In
practice, use class diagrams or code navigation only when the
implementation detail needs explanation. Do not generate a huge class
diagram for the entire application.

## 9.5 Diagram review checklist

-   [ ] Every box has a meaningful name.
-   [ ] Every component has a responsibility.
-   [ ] External systems are clearly distinguished.
-   [ ] Relationships are labeled with their purpose or protocol where
    useful.
-   [ ] The diagram has a clear scope and level.
-   [ ] The diagram matches the current implementation or intended
    design.
-   [ ] Unconfirmed or planned elements are marked as planned.

------------------------------------------------------------------------

# 10. Templates --- UML diagrams

C4 communicates system structure at different levels. UML diagrams
explain specific behavior, domain structure and interactions.

## 10.1 Use-case diagram

Use when you need to clarify actors and system capabilities.

``` mermaid
flowchart LR
    Customer([Customer])
    Admin([Administrator])

    subgraph System["Application"]
        UC1([Register])
        UC2([Sign in])
        UC3([Place order])
        UC4([Manage products])
    end

    Customer --> UC1
    Customer --> UC2
    Customer --> UC3
    Admin --> UC2
    Admin --> UC4
```

This is a simple use-case-style flowchart, not a formal UML use-case
notation.

## 10.2 Class diagram

Use to explain important domain classes and their relationships.

``` mermaid
classDiagram
    class Customer {
        +Long id
        +String name
        +String email
    }

    class Order {
        +Long id
        +LocalDateTime createdAt
        +OrderStatus status
        +calculateTotal()
    }

    class OrderItem {
        +Long id
        +Integer quantity
        +BigDecimal unitPrice
        +subtotal()
    }

    Customer "1" --> "0..*" Order : places
    Order "1" *-- "1..*" OrderItem : contains
```

Check multiplicities and lifecycle ownership against actual business
rules. Do not model every database column in a high-level domain
diagram.

## 10.3 Sequence diagram

Use to explain the order of interactions in one use case.

``` mermaid
sequenceDiagram
    actor Customer
    participant API as OrderController
    participant Service as OrderService
    participant Inventory as InventoryService
    participant DB as Database

    Customer->>API: POST /orders
    API->>Service: createOrder(request)
    Service->>Inventory: checkAvailability(items)
    Inventory-->>Service: availability result

    alt Items available
        Service->>DB: save order
        DB-->>Service: saved order
        Service-->>API: order result
        API-->>Customer: 201 Created
    else Items unavailable
        Service-->>API: business error
        API-->>Customer: 409 Conflict
    end
```

Use real endpoint semantics and actual transaction boundaries. The
diagram is illustrative, not a prescription for a particular status
code.

## 10.4 Activity diagram / workflow

``` mermaid
flowchart TD
    A([Start]) --> B[Receive order]
    B --> C{Customer valid?}
    C -- No --> D[Reject request]
    C -- Yes --> E{Stock available?}
    E -- No --> F[Report unavailable stock]
    E -- Yes --> G[Create order]
    G --> H[Confirm order]
    D --> I([End])
    F --> I
    H --> I
```

## 10.5 State machine

Use when an entity has meaningful lifecycle states and allowed
transitions.

``` mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> CONFIRMED
    DRAFT --> CANCELLED
    CONFIRMED --> PROCESSING
    CONFIRMED --> CANCELLED
    PROCESSING --> COMPLETED
    PROCESSING --> FAILED
    COMPLETED --> [*]
    CANCELLED --> [*]
    FAILED --> [*]
```

Replace the states and transitions with domain-approved rules. Define
which actor or operation is allowed to trigger each transition.

------------------------------------------------------------------------

# 11. Template --- Domain model and module boundaries

Create `docs/architecture/domain/module-map.md`.

``` markdown
# Domain and Module Map — [Project Name]

## 1. Core domain
What is the central business capability?
What business rules create the most value or complexity?

## 2. Supporting domains
| Domain | Responsibility | Priority |
|---|---|---|
| | | Core / Supporting / Generic |

## 3. Module map
| Module | Owns | Public capabilities | Must not own |
|---|---|---|---|
| Identity | | | |
| Catalog | | | |
| Orders | | | |
| Inventory | | | |

## 4. Dependency rules
- Module A may depend on:
- Module A must not depend on:
- Cross-module communication mechanism:
- Shared contracts / DTO policy:

## 5. Ownership
| Business concept / data | Owning module | Other modules access it through |
|---|---|---|
| | | |

## 6. Boundary decisions
- Why are these responsibilities grouped?
- Which dependencies are unavoidable?
- Which dependencies are prohibited?
- How are circular dependencies prevented?

## 7. Validation
- Architecture tests:
- Module tests:
- Review owner:
```

### Boundary principles

-   Group functionality by business responsibility, not only by
    technical file type.
-   Keep module internals private where possible.
-   Expose explicit interfaces or contracts.
-   Avoid circular dependencies.
-   Avoid sharing mutable domain entities across module boundaries.
-   Keep data ownership explicit.
-   Prefer the smallest cross-module contract that meets the use case.

### Example module structure --- modular monolith

``` text
com.example.application
├── identity
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
├── catalog
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
├── orders
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
└── inventory
    ├── api
    ├── application
    ├── domain
    └── infrastructure
```

This is one possible organization, not a mandatory package layout. Avoid
creating empty layers or packages without a meaningful responsibility.

------------------------------------------------------------------------

# 12. Template --- Data model and ownership

Create `docs/architecture/data/data-model.md`.

``` markdown
# Data Model — [Project Name]

## 1. Data requirements
- Main entities:
- Expected data volume:
- Read patterns:
- Write patterns:
- Reporting requirements:
- Retention requirements:

## 2. Entity catalogue
| Entity | Purpose | Owning module | Sensitive? |
|---|---|---|---|
| | | | |

## 3. Relationships
| Parent | Relationship | Child | Business meaning |
|---|---|---|---|
| | 1-to-many / many-to-many | | |

## 4. Integrity rules
- Primary keys:
- Foreign keys:
- Unique constraints:
- Not-null constraints:
- Check constraints:
- Transaction boundaries:

## 5. Query and performance considerations
- Important queries:
- Index candidates:
- Pagination:
- Expected hotspots:
- Measurement plan:

## 6. Consistency
- Required consistency:
- Eventual consistency acceptable? Why?
- Concurrent update behavior:
- Duplicate operation behavior:

## 7. Backup and recovery
- Backup frequency:
- Retention:
- Recovery objective:
- Restore test plan:

## 8. Decisions and open questions
-
```

### Database selection checklist

-   [ ] Is the data relational, document-oriented, key-value, graph or
    another shape?
-   [ ] What are the dominant read/write access patterns?
-   [ ] Are ACID transactions and relational integrity important?
-   [ ] What consistency guarantees are required?
-   [ ] What are the indexing and query needs?
-   [ ] What are the backup and recovery requirements?
-   [ ] Can the team operate the chosen technology reliably?

### Data ownership in a modular monolith vs microservices

A modular monolith can use one physical database while keeping logical
ownership within modules. A microservices system should generally make
each service the owner of its data and avoid other services directly
manipulating its tables.

Do not confuse one physical database with unrestricted shared ownership.

------------------------------------------------------------------------

# 13. Template --- API and integration contracts

Create `docs/architecture/integration/integration-contracts.md`.

``` markdown
# API and Integration Contracts

## 1. Interface
- Name:
- Owner:
- Consumers:
- Protocol:
- Version:

## 2. Operation
- Method / event:
- Path / topic:
- Purpose:
- Authentication:
- Authorization:

## 3. Request
```json
{
  "exampleField": "value"
}
```

## 4. Response

``` json
{
  "id": 123,
  "status": "CREATED"
}
```

## 5. Validation and errors

  Condition                Error code / response   Retryable?
  ------------------------ ----------------------- ------------
  Invalid input                                    No
  Unauthorized                                     No
  Dependency unavailable                           Depends

## 6. Operational behavior

-   Timeout:
-   Retry policy:
-   Idempotency:
-   Rate limit:
-   Correlation identifier:
-   Compatibility / versioning policy:

## 7. Data and privacy

-   Data exchanged:
-   Sensitive fields:
-   Retention:
-   Logging restrictions:

## 8. Examples and tests

-   Contract tests:
-   Example request:
-   Example response:

```{=html}
<!-- -->
```

    For asynchronous contracts, additionally document:
    - Event name and version.
    - Event producer and consumers.
    - Delivery guarantees.
    - Ordering expectations.
    - Duplicate handling.
    - Schema evolution.
    - Dead-letter / failed-message handling.
    - Replay behavior, if supported.

    Never promise exactly-once business effects simply because a messaging platform offers a particular delivery mode. Design consumers to handle duplicates safely when the delivery model can produce them.

    ---

    # 14. Template — Security design

    Create `docs/architecture/security/security-design.md`.

    ```markdown
    # Security Design — [Project Name]

    ## 1. Assets to protect
    | Asset | Why it matters | Sensitivity |
    |---|---|---|
    | User credentials | | |
    | Personal data | | |
    | Business records | | |

    ## 2. Actors and trust boundaries
    - Anonymous users:
    - Authenticated users:
    - Administrators:
    - Internal services:
    - External providers:

    ## 3. Authentication
    - Authentication mechanism:
    - Identity provider:
    - Token / session model:
    - MFA requirement:
    - Credential lifecycle:

    ## 4. Authorization
    | Role / permission | Resource | Allowed action | Restrictions |
    |---|---|---|---|
    | | | | |

    ## 5. Data protection
    - TLS:
    - Encryption at rest:
    - Secret management:
    - Data minimization:
    - Retention and deletion:
    - Backup protection:

    ## 6. Input and API protection
    - Validation:
    - Rate limiting:
    - Abuse protection:
    - CORS / CSRF considerations:
    - File upload restrictions:

    ## 7. Audit
    - Critical operations:
    - Actor identity:
    - Timestamp:
    - Correlation ID:
    - Audit retention:

    ## 8. Threats and mitigations
    | Threat | Affected asset | Mitigation | Verification |
    |---|---|---|---|
    | Unauthorized access | | | |
    | Credential leakage | | | |
    | Injection | | | |
    | Sensitive data exposure | | | |

    ## 9. Security verification
    - Authentication tests:
    - Authorization tests:
    - Dependency / vulnerability scanning:
    - Secret scanning:
    - Logging review:

### Security distinctions to preserve

-   Authentication answers: **Who are you?**
-   Authorization answers: **What are you allowed to do?**
-   OAuth 2.0 is an authorization framework.
-   OpenID Connect adds an authentication layer on top of OAuth 2.0.
-   JWT is a token format; a JWT is not automatically secure just
    because it is signed.
-   RBAC bases access on roles; ABAC evaluates attributes and policies.

Security is not a final phase. Revisit it when requirements, data flows,
integrations or trust boundaries change.

------------------------------------------------------------------------

# 15. Template --- Resilience and failure design

Create `docs/architecture/resilience.md`.

``` markdown
# Resilience Design — [Project Name]

## 1. Critical dependencies
| Dependency | Why needed | Failure impact |
|---|---|---|
| Database | | |
| Identity provider | | |
| Payment provider | | |

## 2. Failure scenarios
| Scenario | Expected behavior | User-visible result |
|---|---|---|
| Database unavailable | | |
| External API timeout | | |
| Duplicate request | | |
| Message delivered twice | | |
| Partial workflow failure | | |

## 3. Policies
| Mechanism | Where used | Configuration / rule | Why |
|---|---|---|---|
| Timeout | | | |
| Retry | | | |
| Circuit breaker | | | |
| Bulkhead | | | |
| Fallback | | | |
| Rate limiting | | | |
| Idempotency | | | |

## 4. Distributed workflows
- Saga required? Why?
- Compensation actions:
- Outbox required? Why?
- Eventual consistency acceptable? Where?
- Reconciliation process:

## 5. Verification
- Failure injection / simulation:
- Retry tests:
- Duplicate delivery tests:
- Recovery tests:
```

### Important rules

-   Set timeouts for remote calls; do not wait indefinitely.
-   Retry only failures that may be transient.
-   Use bounded retries and consider backoff.
-   Avoid retry storms.
-   Make non-idempotent operations safe against duplicate requests where
    required.
-   A fallback must not lie about the business outcome.
-   For distributed business transactions, define compensation and
    reconciliation behavior.

------------------------------------------------------------------------

# 16. Template --- Testing and architectural fitness functions

Create `docs/architecture/testing/architecture-test-strategy.md`.

``` markdown
# Test Strategy — [Project Name]

## 1. Testing objectives
What must be proven before release?

## 2. Test levels
| Test type | What it verifies | Main scope |
|---|---|---|
| Unit | Local business behavior | Class / function |
| Integration | Collaboration with infrastructure or dependencies | Component boundary |
| API / contract | Interface compatibility | API / message |
| End-to-end | Critical user workflow | Whole system |
| Performance | Latency and throughput | System under load |
| Security | Access control and vulnerabilities | Trust boundaries |
| Architecture | Structural constraints | Modules / dependencies |

## 3. Critical business scenarios
| Requirement | Scenario | Test type | Automated? |
|---|---|---|---|
| FR-001 | | | |

## 4. Architecture fitness functions
| ID | Architectural rule | Automated check | Pipeline stage |
|---|---|---|---|
| AF-001 | No circular module dependencies | | |
| AF-002 | Domain must not depend on web controllers | | |
| AF-003 | Critical endpoint meets latency target | | |

## 5. Release criteria
- Required tests pass:
- Security checks pass:
- Architecture rules pass:
- Performance target met:
- Known risks accepted by:
```

### Example --- ArchUnit rule for Java

``` java
@AnalyzeClasses(packages = "com.example")
class ArchitectureTest {

    @ArchTest
    static final ArchRule servicesShouldNotDependOnControllers =
        noClasses()
            .that().resideInAPackage("..service..")
            .should().dependOnClassesThat()
            .resideInAPackage("..controller..");
}
```

Adapt package names and rules to the actual architecture. A test is
valuable only when it protects a real architectural constraint.

------------------------------------------------------------------------

# 17. Template --- Deployment and operations

Create `docs/architecture/operations/deployment.md`.

``` markdown
# Deployment Design — [Project Name]

## 1. Environments
| Environment | Purpose | Data | Access |
|---|---|---|---|
| Local | Development | Local / test | Developers |
| Test | Automated / manual verification | Test data | Team |
| Staging | Production-like validation | Sanitized data | Authorized team |
| Production | Real users | Production data | Restricted |

## 2. Runtime components
| Component | Runtime / technology | Port / endpoint | Dependencies |
|---|---|---|---|
| Frontend | | | |
| Backend | | | |
| Database | | | |

## 3. Configuration
- Environment variables:
- Secrets manager:
- Database configuration:
- External provider configuration:

## 4. Build and CI/CD
1. Checkout source.
2. Compile.
3. Run automated tests.
4. Run static / security checks.
5. Build artifact or image.
6. Publish artifact.
7. Deploy to target environment.
8. Verify health.
9. Monitor release.

## 5. Database changes
- Migration tool:
- Migration policy:
- Backup before risky changes:
- Rollback / forward-fix strategy:

## 6. Deployment and rollback
- Deployment procedure:
- Health verification:
- Rollback trigger:
- Rollback procedure:
- Responsible person:

## 7. Availability and recovery
- Backup schedule:
- Restore procedure:
- Recovery Time Objective (RTO):
- Recovery Point Objective (RPO):

## 8. Operational ownership
- Service owner:
- Escalation:
- Runbook:
```

### Container example

``` dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/application.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

Treat this as a minimal illustration. A production image may require a
non-root user, pinned base image, health checks, vulnerability scanning
and a controlled build process.

------------------------------------------------------------------------

# 18. Template --- Observability and runbook

Create `docs/architecture/operations/runbook.md`.

``` markdown
# Operational Runbook — [Project Name]

## 1. Service overview
- Service name:
- Owner:
- Criticality:
- Health endpoint:
- Dashboard:
- Log search:

## 2. Key indicators
| Indicator | Target / threshold | Alert condition |
|---|---|---|
| Request latency | | |
| Error rate | | |
| Request throughput | | |
| CPU / memory | | |
| Database connections | | |
| Queue lag | | |

## 3. Logs
- Required event fields:
- Correlation ID:
- Sensitive information that must never be logged:

## 4. Metrics
- Business metrics:
- Technical metrics:
- Resource metrics:

## 5. Traces
- Critical request paths:
- External calls to trace:
- Correlation strategy:

## 6. Incident procedures
### Symptom:
### Initial checks:
1.
2.
3.

### Mitigation:
1.
2.

### Recovery verification:
1.
2.

### Escalation:
- Contact / team:
- Conditions:

## 7. Known failure modes
| Symptom | Likely cause | Investigation | Recovery |
|---|---|---|---|
| | | | |
```

Remember the distinction: - Monitoring helps detect known problems. -
Observability helps investigate why a system behaves unexpectedly. -
Logs, metrics and traces provide complementary evidence.

------------------------------------------------------------------------

# 19. Template --- Architecture review

Use this at the end of a design phase, before a major release, or when a
significant requirement changes.

``` markdown
# Architecture Review — [Project Name]

- Review date:
- Reviewers:
- Version / commit:
- Scope:

## 1. Requirements
- [ ] Business problem is clear.
- [ ] Functional requirements are traceable.
- [ ] Quality attributes are prioritized and measurable.
- [ ] Constraints and assumptions are recorded.

## 2. Structure
- [ ] Architecture style is justified.
- [ ] Components have clear responsibilities.
- [ ] Module boundaries are explicit.
- [ ] Coupling is controlled.
- [ ] Cohesion is high within modules.
- [ ] Circular dependencies are prevented.

## 3. Data and integration
- [ ] Data ownership is clear.
- [ ] Integrity and transaction rules are clear.
- [ ] APIs / events have explicit contracts.
- [ ] Consistency expectations are understood.
- [ ] Duplicate and retry behavior is addressed.

## 4. Security and resilience
- [ ] Authentication is defined.
- [ ] Authorization is defined and tested.
- [ ] Sensitive data is protected.
- [ ] Failure behavior is understood.
- [ ] Critical operations are auditable.

## 5. Verification and operations
- [ ] Critical business flows are tested.
- [ ] Architecture constraints are automated where practical.
- [ ] CI/CD is defined.
- [ ] Logs, metrics and traces are considered.
- [ ] Backup and recovery are planned.
- [ ] Deployment and rollback are documented.

## 6. Decisions and risks
- [ ] Important decisions have ADRs.
- [ ] Alternatives and trade-offs are recorded.
- [ ] Technical debt is visible.
- [ ] Open risks have owners.

## 7. Findings
| Finding | Severity | Action | Owner | Due date |
|---|---|---|---|---|
| | | | | |

## 8. Outcome
Approved | Approved with actions | Rework required

Rationale:
```

------------------------------------------------------------------------

# 20. Worked mini-example --- Online order application

This is an illustrative example to show how the templates connect. It is
not a universal architecture recommendation.

## 20.1 Brief

**Problem:** A retailer needs to manage customers, products, stock and
orders in one application.

**Main actors:** Customer, employee, administrator.

**Main capabilities:** - Browse products. - Manage catalogue. - Place
orders. - Check stock. - Track order status.

## 20.2 Example requirements

  ID       Requirement
  -------- -------------------------------------------------------
  FR-001   A customer can browse active products
  FR-002   A customer can create an order
  FR-003   The system validates stock before confirming an order
  FR-004   An employee can update order status
  FR-005   An administrator can manage products

## 20.3 Example quality scenario

**QA-001 --- Availability of catalogue**

-   Attribute: Performance.
-   Source: Customer.
-   Stimulus: Requests a product page.
-   Environment: Normal expected traffic.
-   Artifact: Catalogue API.
-   Response: Returns a paginated product list.
-   Measure: Team-defined p95 latency target.

## 20.4 Example initial style decision

A modular monolith is a candidate because the capabilities form one
business application and independent deployment has not yet been
established as a requirement.

Potential modules: - Identity. - Catalogue. - Inventory. - Orders.

This decision must be revisited if independent deployment, team autonomy
or different scaling requirements become real needs.

## 20.5 Example sequence

``` mermaid
sequenceDiagram
    actor Customer
    participant API
    participant OrderService
    participant Inventory
    participant DB

    Customer->>API: Create order
    API->>OrderService: createOrder()
    OrderService->>Inventory: verify availability
    Inventory-->>OrderService: available
    OrderService->>DB: Save order
    DB-->>OrderService: Order saved
    OrderService-->>API: Order created
    API-->>Customer: Confirmation
```

## 20.6 Example ADR title

`ADR-0001: Use a modular monolith for the initial release`

The ADR should document why it fits, which alternatives were evaluated,
the accepted limitations and the conditions that would trigger
reconsideration.

## 20.7 Example fitness functions

-   No circular dependencies between business modules.
-   Controllers do not contain business rules.
-   Inventory changes are protected by transaction and concurrency
    tests.
-   Unauthorized users cannot access administrative operations.

------------------------------------------------------------------------

# 21. Project completion map

Use this concise checklist when starting a real project.

## Discovery

-   [ ] Project brief
-   [ ] Actors and use cases
-   [ ] Functional requirements
-   [ ] Quality scenarios
-   [ ] Constraints, assumptions and risks

## Architecture

-   [ ] Architecture style evaluation
-   [ ] ADR for major decisions
-   [ ] C4 Context
-   [ ] C4 Containers
-   [ ] Module map
-   [ ] Component diagram where useful

## Design

-   [ ] Domain model
-   [ ] Class diagram where useful
-   [ ] Sequence diagrams for critical workflows
-   [ ] Data model
-   [ ] API and integration contracts
-   [ ] Security design
-   [ ] Failure and resilience design

## Engineering

-   [ ] Code organization
-   [ ] Dependency rules
-   [ ] Unit and integration tests
-   [ ] Architecture fitness functions
-   [ ] API documentation

## Production

-   [ ] Deployment design
-   [ ] CI/CD pipeline
-   [ ] Secret and configuration management
-   [ ] Logs, metrics and traces
-   [ ] Alerts and runbook
-   [ ] Backup and recovery
-   [ ] Rollback procedure

## Evolution

-   [ ] ADR review
-   [ ] Architecture review
-   [ ] Technical debt backlog
-   [ ] Documentation updates
-   [ ] Fitness function updates

------------------------------------------------------------------------

# 22. Final principles

1.  Understand the business problem before choosing technologies.
2.  Prioritize measurable quality attributes.
3.  Choose the simplest architecture that satisfies the real
    requirements.
4.  Make trade-offs explicit.
5.  Aim for high cohesion and low coupling.
6.  Protect module boundaries and data ownership.
7.  Use architecture patterns only when they solve a real problem.
8.  Treat security, resilience and operations as architecture concerns.
9.  Record important decisions and the alternatives considered.
10. Automate checks for architectural properties that matter.
11. Keep diagrams and documentation aligned with the implementation.
12. Revisit the architecture as the system and its constraints evolve.

> **The goal is not to produce the most sophisticated architecture. The
> goal is to produce a system whose structure fits its requirements,
> whose decisions are understood, and whose evolution remains
> manageable.**
