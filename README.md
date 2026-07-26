# ResolviaAI 🤖
### AI-Powered Smart Automated Ticket Management System with Human-in-Loop Escalation

<div align="center">

![Java](https://img.shields.io/badge/Java-17-orange?style=for-the-badge&logo=java)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-6DB33F?style=for-the-badge&logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql)
![ChatGPT](https://img.shields.io/badge/ChatGPT-GPT--4o_Mini-74aa9f?style=for-the-badge&logo=openai)
![JWT](https://img.shields.io/badge/JWT-Auth-000000?style=for-the-badge&logo=jsonwebtokens)
![HTML CSS JS](https://img.shields.io/badge/Frontend-HTML_CSS_JS-F7DF1E?style=for-the-badge&logo=javascript)

**Built for Hackathon 2026** &nbsp;|&nbsp; Full-Stack &nbsp;|&nbsp; AI/ML Integration &nbsp;|&nbsp; REST API

</div>

---

## 📌 What is ResolviaAI?

ResolviaAI is a full-stack intelligent IT support platform that eliminates manual ticket triage entirely. When a user submits a support ticket, ChatGPT AI instantly analyzes it, classifies it, scores its confidence, and either **resolves it automatically** or **escalates it to an admin** — all without any human deciding who handles what.

The system implements a genuine **Human-in-the-Loop** architecture: AI handles what it's confident about, and humans step in only when nuance is required.

---

## 🎯 The Problem We Solve

Traditional IT helpdesks suffer from:
- ❌ Manual ticket routing wastes admin time
- ❌ Non-technical requests flood the support queue
- ❌ No intelligent prioritization — everything looks the same
- ❌ Users wait hours for simple, well-known fixes

**ResolviaAI solves all four** with an AI-first pipeline that processes tickets in seconds.

---

## ✨ Key Features

### 🤖 AI Pipeline (Core)
- **Auto-Resolution** — High-confidence tickets (≥75%) are resolved instantly by ChatGPT AI with step-by-step solutions. No admin needed.
- **Smart Classification** — AI determines the correct category (Software/Hardware/Network/General) and overrides any incorrect user selection automatically.
- **Confidence Scoring** — Every ticket gets an AI confidence score (0–100%) that drives routing, priority assignment, and resolution type.
- **Non-Technical Detection** — ChatGPT identifies non-IT requests (personal issues, medical queries, random text) and auto-rejects them instantly — keeping the admin queue clean.

### 🔁 Human-in-Loop Escalation
- Low-confidence tickets (< 75%) are sent to admins with the AI's draft solution pre-filled.
- Admins choose from **3 resolution scenarios**:
  - **Case 1** — Accept AI solution as-is (Auto)
  - **Case 2** — Edit AI solution (AI + Human)
  - **Case 3** — Write manual solution (Human override)
- When the ChatGPT API is unavailable, tickets are flagged appropriately and only Case 3 is shown to admins — no fake confidence scores ever displayed.

### 🛡️ Security & Access Control
- **JWT Authentication** — Stateless token-based auth with role claims embedded
- **Email Domain Restriction** — `@gmail.com` → USER only, `@psnacet.edu.in` → ADMIN only
- **Admin Passkey** — Secret passkey required to register as admin
- **Route Guards** — Frontend and backend both enforce role-based access independently

### 😂 Punishment System (Anti-Spam)
- Daily non-technical ticket counter per user (resets at midnight)
- **Count 3** → Yellow warning toast + persistent dashboard banner
- **Count 4** → Orange "Final Warning" banner
- **Count 5** → 60-minute block with live countdown timer
- **After cooldown** — Every subsequent non-technical ticket that day triggers an **immediate new 60-minute block**. No free passes.
- Pure localStorage implementation — zero backend changes required.

### 📊 Admin Analytics
- Real-time dashboard with pie chart (ticket distribution) and bar chart (monthly trends)
- AI Confidence Score panel showing overall system effectiveness %
- Top 5 ticket categories ranked by volume
- Ticket Type column (Technical / Non-Technical) across all admin tables

### 👤 Profile System
- Profile photos stored as base64 in localStorage — no server storage needed
- **Privacy toggle** — Users control whether admins can see their profile photo
- **Admin Unique ID** — Every admin gets a stable `RVA-XXXX` identifier
- Admins can view any user's full profile + ticket history (read-only)

---

## 🏗️ System Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        FRONTEND                             │
│   HTML/CSS/JS  ←→  common.js  ←→  dashboard.js              │
│   admin-dashboard.js  ←→  script.js                         │
└──────────────────────┬──────────────────────────────────────┘
                       │ REST API (JWT Bearer Token)
┌──────────────────────▼──────────────────────────────────────┐
│                    SPRING BOOT BACKEND                      │
│                                                             │
│  AuthController  TicketController  AdminController          │
│        │                │                 │                 │
│  AuthService      TicketService      AdminService           │
│                        │                                    │
│            ┌───────────┼───────────────┐                    │
│            ▼           ▼               ▼                    │
│   AiClassifierService  AiSolutionService  AiRoutingService  │
│            └───────────┼───────────────┘                    │
│                        ▼                                    │
│              ChatGPTServiceWrapper                          │
│                        │                                    │
└────────────────────────┼────────────────────────────────────┘
                         │ HTTPS
┌────────────────────────▼────────────────────────────────────┐
│              OpenAI GPT-4o Mini API                         │
└─────────────────────────────────────────────────────────────┘
                         │
┌────────────────────────▼────────────────────────────────────┐
│                    PostgreSQL Database                      │
│           Users  ·  Tickets  ·  PasswordResetTokens         │
└─────────────────────────────────────────────────────────────┘
```

---

## 🔄 Ticket Lifecycle

```
User submits ticket
        │
        ▼
  AiSolutionService ──► ChatGPT: "Is this technical?"
        │
        ├── NOT_TECHNICAL ──► Status: RESOLVED
        │                     Type: NON_TECHNICAL
        │                     (AI auto-rejects, never reaches admin)
        │
        └── TECHNICAL ──► AiClassifierService
                                │
                                ▼
                         Confidence Score
                                │
                     ┌──────────┴──────────┐
                     │                     │
                  >= 75%                < 75%
                     │                     │
                     ▼                     ▼
              AUTO RESOLVED          IN_PROGRESS
              (AI Solved)         (Admin Review Queue)
                                          │
                                          ▼
                                   Admin chooses:
                                   Case 1: Accept AI
                                   Case 2: Edit AI
                                   Case 3: Manual write
                                          │
                                          ▼
                                       RESOLVED
```

---

## 🗂️ Project Structure

```
resolviai/
│
├── 📁 frontend/
│   ├── index.html                  # Landing page
│   ├── login.html                  # Login
│   ├── register.html               # Registration with role selection
│   ├── forgot-password.html        # Password recovery
│   ├── reset-password.html         # Password reset
│   │
│   ├── dashboard.html              # User dashboard
│   ├── create-ticket.html          # Ticket submission form
│   ├── ticket-info.html            # Pending ticket status (auto-refresh)
│   ├── ticket-solution.html        # Resolved ticket + solution
│   ├── ticket-success.html         # Submission confirmation
│   ├── profile.html                # User profile (own + admin view)
│   ├── settings.html               # User settings
│   │
│   ├── admin-dashboard.html        # Admin overview + charts
│   ├── ticket-management.html      # Full ticket table with filters
│   ├── admin-ticket-detail.html    # Ticket detail + resolution form
│   ├── ai-decision-panel.html      # AI statistics panel
│   ├── admin-profile.html          # Admin profile
│   ├── admin-settings.html         # Admin settings
│   │
│   ├── style.css                   # Global styles + auth pages
│   ├── dashboard.css               # User page styles
│   ├── admin-dashboard.css         # Admin page styles
│   │
│   ├── common.js                   # Shared utilities (auth, toast, modal)
│   ├── script.js                   # Auth page logic
│   ├── dashboard.js                # User page logic + AI pipeline UI
│   ├── admin-dashboard.js          # Admin page logic + charts
│   └── profile-pic-utils.js        # Profile picture helpers
│
└── 📁 backend/  (Spring Boot)
    └── src/main/java/com/SmartHITL/AI_Application/
        │
        ├── 📁 ai/
        │   ├── AiClassificationResult.java   # DTO: category + confidence
        │   ├── AiClassifierService.java       # ChatGPT classification call
        │   ├── AiRoutingService.java          # Confidence → AUTO/HUMAN
        │   ├── AiSolutionService.java         # ChatGPT solution generation
        │   └── ChatGPTServiceWrapper.java      # Raw ChatGPT API client
        │
        ├── 📁 config/
        │   ├── CorsConfig.java                # CORS for localhost:5500
        │   ├── JwtAuthenticationFilter.java   # JWT extraction per request
        │   ├── PasswordConfig.java            # BCrypt bean
        │   └── SecurityConfig.java            # Route security rules
        │
        ├── 📁 controller/
        │   ├── AuthController.java            # /api/auth/**
        │   ├── ForgotPasswordController.java  # /api/auth/forgot|reset
        │   ├── TicketController.java          # /api/tickets/**
        │   ├── AdminController.java           # /api/admin/**
        │   └── UserController.java            # /api/user/**
        │
        ├── 📁 service/
        │   ├── AuthService.java               # Register + login logic
        │   ├── JwtService.java                # Token generation + validation
        │   ├── TicketService.java             # Full AI pipeline orchestration
        │   ├── AdminService.java              # Admin operations + stats
        │   └── PasswordResetService.java      # Password reset flow
        │
        ├── 📁 entity/
        │   ├── User.java                      # users table
        │   ├── Ticket.java                    # tickets table
        │   └── Role.java                      # USER / ADMIN enum
        │
        ├── 📁 dto/
        │   ├── AuthResponseDTO.java
        │   ├── LoginRequestDTO.java
        │   ├── RegisterRequestDTO.java
        │   ├── AdminStatsDTO.java
        │   ├── UserProfileDTO.java
        │   └── ResolveTicketRequestDTO.java
        │
        ├── 📁 repository/
        │   ├── UserRepository.java
        │   ├── TicketRepository.java          # Custom: countRecentDuplicates
        │   └── PasswordResetTokenRepository.java
        │
        ├── 📁 exception/
        │   ├── GlobalExceptionHandler.java
        │   └── ErrorResponse.java
        │
        └── 📁 token/
            └── PasswordResetToken.java
```

---

## 🚀 Getting Started

### Prerequisites
- Java 17+
- Maven 3.8+
- PostgreSQL 14+
- ChatGPT API Key ([Get one here](https://platform.openai.com/api-keys))
- Any live server for frontend (VS Code Live Server / XAMPP)

### 1. Clone the Repository
```bash
git clone https://github.com/your-username/resolviai.git
cd resolviai
```

### 2. Set Up PostgreSQL Database
```sql
CREATE DATABASE resolviaai;
CREATE USER resolviaai_user WITH PASSWORD 'your_password';
GRANT ALL PRIVILEGES ON DATABASE resolviaai TO resolviaai_user;
```

### 3. Configure Backend
Edit `src/main/resources/application.properties`:
```properties
# Database
spring.datasource.url=jdbc:postgresql://localhost:5432/resolviaai
spring.datasource.username=resolviaai_user
spring.datasource.password=your_password
spring.jpa.hibernate.ddl-auto=update

# JWT
jwt.secret=your_256_bit_secret_key_here
jwt.expiration=86400000

# ChatGPT AI
openai.api.key=your_openai_api_key_here
```

### 4. Run the Backend
```bash
cd backend
mvn spring-boot:run
```
Backend starts on `http://localhost:8080`

### 5. Run the Frontend
Open the `frontend/` folder with **VS Code Live Server** or any static file server.
Frontend runs on `http://127.0.0.1:5500`

### 6. Register Your First Admin
- Go to `http://127.0.0.1:5500/register.html`
- Select **ADMIN** role
- Use a `@psnacet.edu.in` email
- Enter passkey: `RESOLVIA@ADMIN2026`

---

## 🔌 API Reference

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| `POST` | `/api/auth/register` | Public | Register new user or admin |
| `POST` | `/api/auth/login` | Public | Login and receive JWT token |
| `POST` | `/api/auth/forgot-password` | Public | Verify email for reset |
| `POST` | `/api/auth/reset-password` | Public | Set new password |
| `GET` | `/api/user/profile` | USER+ADMIN | Get own profile |
| `POST` | `/api/tickets` | USER+ADMIN | Create ticket (triggers AI pipeline) |
| `GET` | `/api/tickets/my` | USER+ADMIN | Get current user's tickets |
| `GET` | `/api/tickets/{id}` | USER+ADMIN | Get single ticket by ID |
| `GET` | `/api/admin/tickets` | ADMIN | Get all tickets |
| `GET` | `/api/admin/stats` | ADMIN | Dashboard statistics |
| `POST` | `/api/admin/tickets/{id}/resolve` | ADMIN | Resolve a ticket |
| `GET` | `/api/admin/users/{id}` | ADMIN | View any user's profile |

---

## 🧠 AI Confidence Score Calibration

| Score Range | Meaning | Action |
|-------------|---------|--------|
| 90 – 100 | Single-step fix (password reset, WiFi toggle) | AUTO resolved |
| 75 – 89 | Common IT issue (crash, overheating, not connecting) | AUTO resolved |
| 55 – 74 | Environment-specific or multi-step diagnosis | → Admin queue |
| 20 – 54 | Vague or needs physical inspection | → Admin queue |
| 0 – 19 | Non-technical / personal / unrelated | AI auto-rejects |

---

## 📸 Screenshots

| Page | Description |
|------|-------------|
| `dashboard.html` | User dashboard with ticket summary and table |
| `create-ticket.html` | Ticket form with punishment countdown banner |
| `ticket-solution.html` | Resolved ticket with step-by-step AI solution |
| `admin-dashboard.html` | Admin overview with charts and ticket table |
| `admin-ticket-detail.html` | Full ticket detail with resolution form |
| `ai-decision-panel.html` | AI statistics and top category breakdown |
| `admin-profile.html` | Admin profile with unique RVA-XXXX ID |

---

## 🛠️ Tech Stack

| Layer | Technology | Purpose |
|-------|-----------|---------|
| Frontend | HTML5, CSS3, Vanilla JS | UI — no frameworks, lightweight |
| Charting | Chart.js | Pie + bar charts on admin dashboard |
| Backend | Spring Boot 3.x | REST API, business logic, AI orchestration |
| AI | OpenAI GPT-4o Mini | Ticket classification + solution generation |
| Database | PostgreSQL 16 | Persistent storage for users + tickets |
| Auth | JWT + BCrypt | Stateless auth, password hashing |
| Build | Maven | Dependency management |

---

## 🔒 Security Design

- **Stateless JWT** — No sessions. Every request authenticated independently via `JwtAuthenticationFilter`
- **BCrypt passwords** — All passwords hashed with BCrypt before storage. Never stored in plain text
- **Role enforcement at two layers** — Frontend route guards (localStorage) + Backend Spring Security (`@hasAuthority`)
- **Email domain whitelist** — Enforced at both frontend validation and `AuthService.java`
- **Duplicate ticket prevention** — Database-level query prevents same-title resubmission within 5 minutes
- **Admin passkey** — Secondary secret required for admin registration beyond email domain check

---

## 💡 Design Decisions Worth Highlighting

### Why no deletion of tickets?
Tickets are permanent audit records. Deleting them would:
- Destroy the AI performance audit trail
- Let users hide their non-technical ticket history
- Remove accountability from the punishment system

### Why store profile photos in localStorage?
Zero server storage cost, instant load, no bandwidth overhead, and gives users full control with a privacy toggle — without any backend schema changes.

### Why the punishment system is frontend-only?
It's intentionally lightweight. The backend still processes every ticket fairly — the punishment is a UX deterrent, not a security gate. This keeps the backend clean and the feature deployable without DB migrations.

### Why two separate ChatGPT calls per ticket?
`AiSolutionService` and `AiClassifierService` are separate because their prompts serve completely different purposes. Merging them into one prompt made outputs less reliable in testing — two focused prompts outperformed one combined prompt.

---

## 👨‍💻 Team

**Team ResolviaAI** — Built with ❤️ for Hackathon 2026

---

## 📄 License

This project is built for educational and hackathon purposes.

---

<div align="center">

⭐ **If you found this project impressive, give it a star!** ⭐

</div>
