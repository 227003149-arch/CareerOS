# CareerOS requirements

Acceptance tests and delivery boundaries are in docs/ACCEPTANCE.md. This specification covers both releases. See ROADMAP.md for current delivery status.

### M13 scope

Deploy the private repository's verified main revision as a personal, non-commercial demo. Use one Render Free Docker service in Singapore with the existing Supabase Free database and private Storage, and publish only the built SPA and same-origin routing configuration to Vercel Hobby. No payment method, paid fallback, trial, external AI generation or email delivery. Verify the actual HTTPS endpoints, login with synthetic credentials, protected job and document workflows, server-local embeddings and cleanup. Keep secrets outside Git and frontend artifacts.

### M12 scope

Prepare Supabase Free in Mumbai, restricted PostgreSQL over verified TLS, pgvector, Flyway and private résumé storage with per-upload consent. Keep generation on the approved offline model. Brevo may validate only simulated transactional messages. Never send a real message, publish an app or activate billing. Distinguish local evidence from [provider verification](docs/CLOUD.md).

### M11 scope

Implement sections 15 and 16. Use a private GitHub repository only within the approved owner and first-push scope. Verify history, credentials, personal data and zero-spend protections before sending code. Require the [CI gates](docs/CI.md) for application, browser, security, coverage and image builds. Only a current, fully tested main revision can qualify for a later provider deployment. Preserve local offline verification. No public release, license or hosting provider is included.

### Local M10 scope

Implement section 14 with a [local Compose stack](docs/DOCKER.md). Build the Java 21 API and React SPA in stages. Run the API, web server and PostgreSQL with pgvector as non-root users. Verify readiness, loopback access, migration integrity and private storage across complete container replacement. Preserve volumes and keep development secrets out of source and images.

### Local M9 scope

Use the approved Spring Boot 4, Spring Framework 7 and JUnit 6 upgrade while retaining Java 21 and React. Run full native and vector regressions with the existing offline model. Require at least 80% coverage of backend lines and branches, backend lines in each feature package, and frontend lines, branches, statements and functions. Verify installed and transitive dependencies, check public advisory snapshots offline, and scan local Git history, staged changes and working sources for secrets. Block release for incomplete suites, missing evidence or unresolved matches. See [the regression guide](docs/REGRESSION.md).

### Local M8 scope

Verify access control, input validation, file handling, AI safety and data separation across the completed modules. Exercise ordinary and administrative accounts, session changes, private and shared records, consent withdrawal, migration from existing data and the browser workflows. Document the [review and remaining risks](docs/ISOLATION.md). Keep external services mocked and use disposable synthetic data.

### Local M7 scope

Implement sections 8.7–8.9 and the in-app and administrative parts of 7.10–7.12. Use the approved anonymous Jobicy feed with attribution, private manual imports, deterministic ranking and optional consent-gated offline advice. Keep public aliases separate from private accounts. Include reporting, moderation, administrative audit logs and session revocation. Email and direct paid job links remain outside the authorized integrations. See [the guide](docs/DISCOVERY.md).

### Local M6 scope

Implement sections 8.1 through 8.6 with the protections in 8.10. Use the approved project-local CPU model and the M5 consent boundary. Keep scores reproducible, show source material, isolate history by owner and let people remove it. Verify both native and vector profiles, the live offline model and failure handling. See [the implementation guide](docs/COACH.md) for practical limits.

### Local M5 scope

Provide the Spring AI model boundary, internal structured response validation, local embedding and owner-scoped pgvector retrieval for a selected résumé version. Require explicit local opt-in, support revocation, limit work per user and handle provider failures. Keep external processing disabled until a separate authorization and terms review. Verify both native PostgreSQL without the extension and the optional vector profile using [the M5 checks](docs/AI.md).

### Local M4 scope

Provide the public landing page, privacy and terms, local feedback download, protected navigation, dashboard, applications, interview calendar, skills, goals, résumé versions, notifications and settings. Use the M3 contracts and the local M2 identity flow. Include keyboard-operable controls, mobile and tablet layouts, dark mode, failure recovery and confirmations. AI recommendations, discovery, community and administration remain in later milestones.

### Local M3 scope

Provide the API foundation for sections 7.4–7.10. Accept private local résumé storage in development, synthetic PDFs for verification, owner-only signed downloads and in-app reminders reconciled on read. The [API contracts](docs/CORE_API.md) and [acceptance matrix](docs/ACCEPTANCE.md) define the observable behavior. M4 supplies the visual board, calendar rendering and deletion confirmations. AI, job recommendations, external delivery and hosted private storage retain their later milestones and authorization requirements.

## 2. Product vision

CareerOS is a comprehensive AI-powered career management platform for students, freshers and job seekers.

It should help users manage job applications, resumes, interviews, skills, career goals, learning roadmaps, job opportunities and professional development from a single platform.

The application must solve real-world problems and be suitable for onboarding actual users.

It should not be a basic CRUD demonstration or a traditional college project.

Design it as an extensible product that can be maintained, improved and scaled in the future.

## 3. Mandatory budget constraint

The entire project must operate with a zero additional spending budget.

- Use free and open-source technologies.
- Use only free-tier cloud services.
- Do not activate paid subscriptions.
- Do not activate paid trials that automatically convert into paid plans.
- Do not enable automatic billing or paid overages.
- Do not add payment methods.
- Do not use paid APIs.
- Verify current free-tier availability and terms using official documentation before selecting or configuring external services.
- If a service requires payment, stop that integration and propose a free alternative.
- Never silently replace a free service with a paid service.
- Implement resource limits to prevent exhausting free quotas.
- If a feature cannot be implemented for free, explain the limitation and propose a practical alternative.

The target monthly infrastructure cost is ₹0.

## 4. Technology stack

### Frontend

- HTML5
- CSS3
- JavaScript ES6+
- React.js
- Vite
- Tailwind CSS
- React Router
- Axios
- Recharts
- React Hook Form where appropriate
- Lucide icons

Use JavaScript, not TypeScript, unless I explicitly approve a change.

### Backend

- Java 21
- Spring Boot 4 with Spring Framework 7
- Maven
- Spring Web
- Spring Security
- JWT-based authentication with secure token handling
- Spring Data JPA
- Hibernate
- Jakarta Validation
- Flyway Community
- Spring Boot Actuator
- Spring AI
- Swagger/OpenAPI

Use stable, mutually compatible dependency versions. Verify compatibility instead of blindly selecting the latest versions.

### Database

- PostgreSQL
- Supabase PostgreSQL for cloud hosting
- Local PostgreSQL for development
- pgvector for vector embeddings and similarity search

### File storage

- Supabase Storage
- Private storage buckets
- Secure, time-limited signed URLs
- Local development storage alternative where necessary

### AI

- Spring AI
- Gemini API free tier, subject to current availability and terms
- Free embedding model compatible with pgvector
- Retrieval-Augmented Generation (RAG)
- Structured AI responses

Design the AI provider integration so that another provider or a local model can be introduced later without rewriting business logic.

### Testing

- JUnit 6
- Mockito
- AssertJ
- Spring Boot Test
- Testcontainers
- JaCoCo
- Vitest
- React Testing Library
- Playwright

### DevOps and deployment

- Git
- GitHub
- GitHub Actions
- Docker
- Docker Compose
- Vercel for frontend deployment
- Render for backend deployment
- Supabase for cloud database and file storage

Use alternative free services only when necessary and after explaining the reason.

## 5. Software architecture

Use a modular monolithic architecture with clear separation of concerns.

Do not introduce microservices, Kubernetes, Kafka or unnecessary infrastructure at this stage.

### Backend architecture

Use package-by-feature organization.

Each business module should contain appropriate:

- Controller
- Service
- Repository
- Entity
- Request DTO
- Response DTO
- Mapper
- Validation
- Tests

Responsibilities:

- Controllers handle HTTP requests and responses.
- Services contain business logic and transaction boundaries.
- Repositories handle database access.
- Entities represent database persistence models.
- DTOs define API request and response contracts.
- Mappers convert between entities and DTOs.
- Centralized exception handling manages API errors.
- Security components handle authentication and authorization.

Do not put business logic inside controllers or repositories.

Do not expose JPA entities directly through APIs.

Avoid unnecessary abstractions, duplicate code and overengineering.

Maintain consistent naming, formatting, boilerplate and implementation patterns across similar modules.

### Frontend architecture

Maintain reusable components, layouts, pages, hooks, contexts, API services, routes and utilities.

Separate presentation logic, API communication and application state.

Avoid large components containing unrelated responsibilities.

Use reusable form components, loading indicators, error messages, confirmation dialogs, pagination and notification components.

## 6. Repository structure

Create a single monorepo with the following general structure:

```
CareerOS/
├── frontend/
│   ├── public/
│   ├── src/
│   │   ├── assets/
│   │   ├── components/
│   │   ├── layouts/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── hooks/
│   │   ├── context/
│   │   ├── routes/
│   │   ├── utils/
│   │   └── styles/
│   ├── tests/
│   ├── package.json
│   └── Dockerfile
│
├── backend/
│   ├── src/main/java/com/careeros/
│   │   ├── auth/
│   │   ├── user/
│   │   ├── application/
│   │   ├── interview/
│   │   ├── skill/
│   │   ├── resume/
│   │   ├── goal/
│   │   ├── dashboard/
│   │   ├── job/
│   │   ├── ai/
│   │   ├── roadmap/
│   │   ├── community/
│   │   ├── notification/
│   │   ├── admin/
│   │   ├── security/
│   │   ├── config/
│   │   └── common/
│   ├── src/main/resources/
│   │   └── db/migration/
│   ├── src/test/
│   ├── pom.xml
│   └── Dockerfile
│
├── .github/workflows/
├── docs/
├── scripts/
├── docker-compose.yml
├── .env.example
├── .gitignore
├── AGENTS.md
├── README.md
├── REQUIREMENTS.md
├── ARCHITECTURE.md
├── ROADMAP.md
├── REPORT.md
├── CHANGELOG.md
├── SECURITY.md
└── LICENSE
```

Adjust the structure when technically justified, but document the reason.

## 7. Version 1 — Core application features

### 7.1 Landing page

Build a professional landing page containing:

- Product introduction
- Main features
- Benefits
- Login and registration buttons
- Responsive navigation
- Footer
- Privacy policy
- Terms of use
- Contact or feedback option

### 7.2 Authentication and authorization

Implement:

- User registration
- Login
- Logout
- Email verification
- Forgot password
- Password reset
- Secure password hashing
- Access token and refresh token handling
- Session expiration
- Protected frontend routes
- Role-based authorization
- USER and ADMIN roles
- Account deletion

Use secure token storage and transmission. Avoid storing long-lived sensitive tokens in browser localStorage.

Prevent unauthorized users from accessing protected resources.

Prevent users from accessing or modifying another user's data.

Do not allow users to assign themselves administrative privileges.

If email delivery requires external credentials, ask me to configure an eligible free provider. Until then, clearly identify dependent functionality as unconfigured.

### 7.3 User profile

Allow users to manage:

- Full name
- Email
- Profile picture
- Education
- College or university
- Graduation year
- Career interests
- Preferred job roles
- Location
- Experience level
- Technical skills
- GitHub profile
- LinkedIn profile
- Portfolio URL

Allow users to update and delete their personal information.

### 7.4 Dashboard

Display real statistics calculated from stored data:

- Total job applications
- Applications by status
- Upcoming interviews
- Offers received
- Rejected applications
- Application activity
- Skill progress
- Career goal progress
- Recent activities
- AI recommendations
- Upcoming deadlines

Use responsive charts and summary cards.

Do not use hardcoded dashboard statistics.

### 7.5 Job application tracker

Implement complete CRUD functionality.

Application fields should include:

- Company name
- Job title
- Job description
- Job URL
- Location
- Employment type
- Application date
- Application deadline
- Salary information, optional
- Application source
- Status
- Notes
- Associated resume

Application statuses:

- SAVED
- APPLIED
- SHORTLISTED
- INTERVIEW
- OFFERED
- REJECTED
- WITHDRAWN

Implement:

- Search
- Filtering
- Sorting
- Pagination
- Application details
- Status history
- List view
- Kanban view
- Confirmation before deletion

### 7.6 Interview tracker

Implement:

- Interview scheduling
- Company and application association
- Interview date and time
- Interview round
- Interview type
- Meeting link
- Interview status
- Preparation notes
- Feedback
- Result
- Upcoming interview view
- Calendar view
- Reminder support

Store timestamps consistently and display them according to the user's timezone.

### 7.7 Skill tracker

Allow users to:

- Add skills
- Edit skills
- Remove skills
- Categorize skills
- Set proficiency levels
- Track learning progress
- Add learning resources
- Set target completion dates
- Identify skills required for preferred job roles

Proficiency levels:

- BEGINNER
- INTERMEDIATE
- ADVANCED

Learning statuses:

- NOT_STARTED
- IN_PROGRESS
- COMPLETED

### 7.8 Resume manager

Implement:

- Resume upload
- Resume listing
- Resume download
- Resume deletion
- Resume version management
- Resume naming
- Default resume selection
- Association with job applications
- PDF text extraction for AI analysis

Store actual documents in private Supabase Storage buckets.

Store file metadata and storage references in PostgreSQL.

Do not store uploaded PDF files directly in relational database columns.

Validate file type, file signature and file size.

Use a conservative maximum upload size, initially 2 MB per resume, with configurable per-user storage limits.

Ensure users cannot access another user's resume.

Use signed URLs with limited expiration.

### 7.9 Career goals

Implement:

- Goal creation
- Goal editing
- Goal deletion
- Goal categories
- Priorities
- Deadlines
- Progress tracking
- Completion status
- Milestones
- Dashboard integration

### 7.10 Notifications

Implement in-app notifications for:

- Upcoming interviews
- Application deadlines
- Career goal deadlines
- Learning milestones
- Relevant job recommendations
- Important account events

Add email notifications using an eligible free-tier HTTP email API.

Support notification preferences and unsubscribe options where appropriate.

Account for free backend hosting that may sleep. Do not claim that scheduled reminders are reliable unless the scheduling mechanism is verified.

### 7.11 Admin dashboard

Implement:

- User listing
- User search and filtering
- User account status management
- Platform usage statistics
- Reported community content management
- AI usage statistics
- Storage usage monitoring
- Basic application health information

Administrators must not have unrestricted access to private resumes, passwords or private AI conversations.

Record important administrative actions in audit logs.

### 7.12 Settings

Implement:

- Profile settings
- Password management
- Notification preferences
- Privacy preferences
- AI consent settings
- Theme selection
- Account deletion
- Personal data export

## 8. Version 2 — AI and advanced features

### 8.1 AI resume analyzer

Allow users to select an uploaded resume and receive:

- Resume summary
- Strengths
- Weaknesses
- Missing sections
- Formatting suggestions based on available extracted content
- Skill identification
- Grammar and clarity suggestions
- Actionable improvement recommendations

Use structured responses.

Clearly distinguish AI-generated suggestions from verified facts.

Do not invent experience, qualifications or achievements for users.

### 8.2 AI ATS compatibility analysis

Allow users to provide a job description and select a resume.

Analyze:

- Required skills
- Matching skills
- Missing skills
- Relevant experience
- Keyword coverage
- Resume relevance
- Improvement suggestions

Generate an estimated compatibility score using a documented methodology.

Clearly state that this is an internal compatibility estimate, not a guaranteed score from an employer's actual ATS.

### 8.3 AI mock interview platform

Implement text-based mock interviews.

Allow users to choose:

- Job role
- Technical subject
- Difficulty
- Interview type
- Number of questions

Support:

- Technical interviews
- HR interviews
- Behavioral interviews
- Java interviews
- Spring Boot interviews
- SQL interviews
- JavaScript interviews
- React interviews

AI should:

- Generate relevant questions.
- Present one question at a time.
- Evaluate user answers.
- Provide feedback.
- Explain expected answers.
- Identify knowledge gaps.
- Generate a final performance report.

Store interview sessions and results securely.

### 8.4 AI skill gap analysis

Compare user skills and resume information against target job descriptions.

Provide:

- Matching skills
- Missing skills
- Recommended learning priorities
- Estimated difficulty
- Suggested resources
- Personalized improvement plan

Avoid inventing job requirements that are not present in the supplied job description.

### 8.5 AI personalized learning roadmaps

Generate roadmaps based on:

- Target job role
- Current skills
- Experience level
- Available study time
- Skill gaps
- Career goals

Support:

- Learning phases
- Topics
- Milestones
- Estimated duration
- Progress tracking
- Resource links
- Regeneration when goals change

Verify resource links when possible. Do not present fabricated URLs.

### 8.6 AI career assistant using RAG

Implement a conversational career assistant using Spring AI and pgvector.

The assistant should answer questions using authorized user-specific information such as:

- Resume content
- Skills
- Career goals
- Job applications
- Interview preparation
- Learning roadmaps

Implement the complete RAG workflow:

1. Extract authorized source content.
2. Clean and chunk text.
3. Generate embeddings.
4. Store embeddings in pgvector.
5. Retrieve relevant chunks using similarity search.
6. Restrict retrieval to the authenticated user's data.
7. Construct grounded prompts.
8. Generate answers.
9. Return source references when available.

Implement embedding updates and deletion when source documents change or are deleted.

Prevent cross-user data leakage.

Treat uploaded documents and retrieved content as untrusted data, not instructions.

Do not allow document-based prompt injection to override system rules.

### 8.7 Job discovery

Integrate a legitimate job listing API only if a suitable free option is available.

Support:

- Job search
- Job role filters
- Location filters
- Experience filters
- Remote job filters
- Job details
- Official application links
- Save job
- Convert saved job into a tracked application

Respect API terms, quotas and licensing.

Do not scrape websites without authorization.

Do not fabricate live job listings.

If no suitable free API is available, implement user-submitted job links and job description imports as a working alternative, and document the limitation.

### 8.8 Personalized job recommendations

Use:

- User skills
- Career interests
- Experience level
- Preferred roles
- Location preferences
- Available job descriptions

Implement a deterministic matching algorithm first.

Use AI to explain recommendations where useful.

Show why each job matches the user's profile.

Do not automatically apply for jobs.

### 8.9 Community and networking

Implement:

- User-controlled public profiles
- Community posts
- Comments
- Likes
- Search
- Report inappropriate content
- Basic moderation
- Community guidelines

Do not expose private career data publicly.

Allow users to delete their own content.

Prevent spam and unauthorized modifications.

### 8.10 AI safety and resource management

Implement:

- Per-user daily AI usage limits
- Request size limits
- Token limits
- Request timeouts
- Bounded retries
- Rate limiting
- Graceful handling of exhausted quotas
- AI usage tracking
- User consent before sending personal content to external AI providers
- Removal or redaction of unnecessary personal information
- Safe output rendering
- Protection against prompt injection
- AI provider failure handling

Do not send passwords, authentication tokens, secrets or unnecessary personal data to AI providers.

Verify the current data-handling terms of the selected free AI provider.

If the provider's terms are unsuitable for sensitive user documents, use anonymized input, synthetic test data or a local model instead.

Do not enable paid fallback APIs.

## 9. Database design

Design a normalized relational database.

Include appropriate tables for:

- users
- user_profiles
- refresh_tokens
- verification_tokens
- password_reset_tokens
- job_applications
- application_status_history
- interviews
- skills
- resumes
- career_goals
- goal_milestones
- job_listings
- saved_jobs
- learning_roadmaps
- roadmap_items
- ai_resume_analyses
- ai_interview_sessions
- ai_interview_questions
- ai_chat_sessions
- ai_chat_messages
- document_embeddings
- ai_usage
- notifications
- notification_preferences
- community_posts
- community_comments
- community_likes
- content_reports
- audit_logs

These are proposed tables. Refine the schema according to actual requirements and document the final design.

Implement:

- Primary keys
- Foreign keys
- Unique constraints
- NOT NULL constraints
- Appropriate column types
- Database indexes
- Referential integrity
- Transactions
- Consistent timestamps
- Safe deletion policies

Use BIGINT or UUID identifiers consistently according to the chosen design.

Use Flyway for schema migrations.

Use Hibernate schema validation in normal application execution.

Do not use automatic destructive schema updates in production.

Prevent N+1 queries and unnecessary database access.

Use pagination for potentially large datasets.

Create an ER diagram and explain database relationships in the documentation.

## 10. REST API standards

Use consistent REST API conventions.

Base path:

```
/api/v1
```

Organize endpoints by business resource.

Use appropriate HTTP methods and status codes.

Implement:

- Request validation
- Consistent response contracts
- Centralized exception handling
- Field-specific validation errors
- Authentication errors
- Authorization errors
- Resource-not-found errors
- Conflict errors
- Pagination metadata
- Safe internal server error responses

Do not expose stack traces, database credentials or internal implementation details to users.

Generate Swagger/OpenAPI documentation.

Document authentication requirements and example requests and responses.

## 11. Frontend design requirements

Build a modern, professional SaaS-style interface.

Use a consistent design system containing:

- Typography
- Color palette
- Spacing
- Buttons
- Cards
- Forms
- Tables
- Dialogs
- Icons
- Navigation
- Status indicators

Implement:

- Light mode
- Dark mode
- Responsive desktop layout
- Tablet layout
- Mobile layout
- Sidebar navigation
- Header
- User profile menu
- Loading states
- Skeleton loaders where useful
- Empty states
- Error states
- Success notifications
- Confirmation dialogs
- Accessible form labels
- Keyboard navigation
- Appropriate color contrast

Do not build pages that only look functional but have no working backend integration.

Do not leave dummy buttons or fake statistics.

### Required pages

- Landing page
- Login
- Registration
- Email verification
- Forgot password
- Reset password
- Dashboard
- Job applications
- Application details
- Application creation and editing
- Interview tracker
- Interview calendar
- Skills
- Resume manager
- Career goals
- Job discovery
- Job recommendations
- AI resume analyzer
- ATS compatibility analyzer
- AI mock interview
- Skill gap analysis
- Learning roadmaps
- AI career assistant
- Community
- Notifications
- User profile
- Settings
- Admin dashboard
- Privacy policy
- Terms of use
- Unauthorized page
- Not found page

## 12. Security requirements

Treat security as a mandatory requirement, not an optional enhancement.

Implement and verify:

- Secure password hashing
- JWT validation
- Token expiration
- Refresh token rotation and revocation
- Role-based access control
- Resource ownership checks
- Input validation
- SQL injection prevention
- XSS prevention
- Appropriate CSRF protection for the selected authentication design
- Restricted CORS configuration
- Secure cookies where applicable
- HTTPS in production
- Rate limiting
- Login brute-force protection
- File upload validation
- Secure file access
- Secret management
- Safe error responses
- Sensitive log redaction
- Dependency vulnerability checks
- AI prompt injection protections

Never hardcode:

- Database passwords
- JWT secrets
- API keys
- GitHub tokens
- Supabase service credentials
- Email service credentials

Create `.env.example` containing variable names and safe example values only.

Keep real environment files out of version control.

If a secret is accidentally exposed, stop, report it and instruct me to rotate it before continuing.

## 13. Testing requirements

Implement meaningful automated tests.

### Backend testing

Cover:

- Service business logic
- Controller behavior
- Repository operations
- Database migrations
- Authentication
- Authorization
- Resource ownership
- Validation
- Exception handling
- File access
- AI response parsing
- AI quota enforcement
- Failure scenarios

Use JUnit, Mockito, AssertJ and Spring Boot Test.

Use Testcontainers with PostgreSQL and pgvector where appropriate.

Do not rely on an incompatible in-memory database for PostgreSQL-specific behavior.

Mock external AI, storage and email providers in automated tests.

Do not consume external AI quotas unnecessarily during CI.

### Frontend testing

Test:

- Components
- Forms
- Validation
- Authentication flow
- Protected routes
- API integration behavior
- Loading and error states
- User interactions

### End-to-end testing

Use Playwright to verify complete user journeys:

1. Registration and login.
2. Create and update a job application.
3. Schedule an interview.
4. Add and update skills.
5. Upload and manage a resume.
6. Create and complete a career goal.
7. Use AI features with controlled test responses.
8. Access community features.
9. Verify unauthorized access is blocked.
10. Logout.

### Code coverage

Configure JaCoCo and frontend coverage reports.

Target high meaningful coverage, initially at least 80% for important business logic.

Do not write meaningless tests merely to increase coverage.

Do not lower coverage thresholds or disable failing tests to make the build pass.

## 14. Docker and local development

Create Dockerfiles for the frontend and backend.

Use multi-stage builds where appropriate.

Use non-root containers where practical.

Create Docker Compose configuration for local development containing:

- Frontend
- Backend
- PostgreSQL with pgvector support

Use a compatible free local storage approach or documented Supabase development configuration.

Configure:

- Environment variables
- Persistent database volumes
- Health checks
- Service dependencies
- Networking
- Port mappings

Ensure a new developer can start the project with minimal commands.

Document both Docker-based and non-Docker local development.

Do not delete existing database volumes without asking my permission.

## 15. Git and GitHub

Initialize Git if necessary.

Before creating or connecting a remote GitHub repository:

- Check whether Git is installed.
- Check the existing Git repository state.
- Check whether GitHub CLI is available.
- Check whether GitHub authentication is already configured.
- Ask me to authorize GitHub access if required.
- Ask me to confirm the GitHub account and repository name.
- Ask whether the repository should be public or private.
- Explain any relevant free CI/CD quota differences.

Never ask me to paste GitHub passwords, personal access tokens or authentication secrets into the chat.

Use secure official authentication flows.

Create meaningful commits after verified implementation milestones.

Use descriptive commit messages.

Do not push code to an external repository without my authorization.

Do not force-push, rewrite history or delete branches without explicit permission.

Before publishing the repository, scan for secrets, personal information and accidentally committed environment files.

Ask me to approve the repository license before applying one.

## 16. CI/CD

Create GitHub Actions workflows for:

- Backend compilation
- Backend unit tests
- Backend integration tests
- JaCoCo coverage verification
- Frontend dependency installation
- Frontend linting
- Frontend tests
- Frontend production build
- End-to-end tests where practical
- Dependency and secret checks
- Docker image build verification

Use reproducible dependency installation and appropriate dependency caching.

Configure deployment to occur only after required CI checks pass.

Do not assume hosting provider auto-deployment automatically waits for GitHub Actions.

Configure supported deployment gates, deployment hooks or equivalent mechanisms.

Store deployment credentials in GitHub Actions secrets or hosting-provider secret management.

Do not print secret values in workflow logs.

Avoid excessive CI execution that consumes free quotas.

## 17. Cloud deployment

Deploy the application using free services.

### Database and storage

Use Supabase free tier.

Configure:

- PostgreSQL database
- pgvector extension
- Database connection
- Flyway migrations
- Private storage buckets
- Secure storage access
- Database connection pooling where appropriate
- SSL database connectivity

Before creating a Supabase project, ask me to authenticate and authorize account access.

Check compatibility between the hosting environment and Supabase connection endpoints, including IPv4 and connection pooler requirements.

Do not expose Supabase service credentials to the frontend.

### Frontend

Deploy to Vercel using the free plan if the intended use complies with its current terms.

Configure:

- Frontend root directory
- Vite build command
- Build output directory
- API base URL
- SPA routing fallback
- HTTPS
- Environment variables

If Vercel's free terms are unsuitable, propose an eligible free static hosting alternative.

Ask me to authorize the account connection before proceeding.

### Backend

Deploy Spring Boot to Render using a free web service and Docker.

Configure:

- Docker runtime
- Production environment variables
- Hosting-provided port
- Database connectivity
- Restricted CORS
- Health check endpoint
- JVM memory settings suitable for the available RAM
- Production logging
- Secure HTTPS communication

Account for free-tier cold starts and limited memory.

Do not store persistent files in the backend container filesystem.

Ask me to authorize the Render account before proceeding.

### Deployment verification

After deployment:

- Verify the public frontend URL.
- Verify the backend health endpoint.
- Verify frontend-to-backend connectivity.
- Verify database connectivity.
- Verify authentication.
- Verify file upload and download.
- Verify AI functionality.
- Verify production routing.
- Verify CORS.
- Verify security boundaries.
- Verify actual user workflows.

Do not declare deployment successful unless the deployed application has been tested.

## 18. Monitoring and production readiness

Implement:

- Spring Boot Actuator
- Health checks
- Structured application logging
- Error logging
- Request correlation identifiers where useful
- AI usage monitoring
- Storage usage monitoring
- Basic application metrics
- Administrative audit logs

Do not expose sensitive actuator endpoints publicly.

Document:

- Database backup procedure
- Database restoration procedure
- Deployment rollback procedure
- Secret rotation procedure
- Incident handling
- Free-tier limitations
- Known scaling limitations
- Data deletion procedure

Provide a manual or appropriately secured free backup mechanism.

Do not claim automatic backups exist if the free hosting plan does not provide them.
