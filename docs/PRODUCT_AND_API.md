# Alliances: agreed prototype scope

## Product rules

- Keep the personally designed landing page as visual reference; the authenticated workspace is a new responsive design.
- Student and Teacher are signup roles. Name, username, role, college, department, and year (student) or designation (teacher) are required.
- College verification is out of scope for this first version. `verification_status` is reserved for a future process and starts as `UNVERIFIED`.
- Any signed-in user may post a project idea/teamup or a research/patent idea/opportunity. The poster reviews join requests and accepts or rejects them.
- Anyone may seek mentorship by describing their project and need. Any experienced student or teacher may offer to mentor.
- Anyone may post ideas for feedback; everyone signed in may comment.
- Anyone may create surveys; signed-in users submit responses; only the creator can inspect individual responses and aggregate results.
- Students and teachers may publish project achievements to the showcase.
- Request sender and receiver can track request status in My Requests. Decisions notify the requester. Accepted team requests create a shared project conversation.

## MySQL model

Core identity is separate from role-specific profile details so later verification or further identity attributes do not reshape module data. Module content shares `content_posts` for common fields and uses `post_skills`, `join_requests`, `comments`, `mentorship_offers`, `surveys`, `survey_questions`, `survey_options`, `survey_responses`, and `showcase_media` for module-specific records. Foreign keys are restrictive by default; authored content is retained if an account is later disabled. See `backend/src/main/resources/db/schema.sql`.

## API outline

All routes except auth and health require a bearer token.

- `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me`, `PATCH /api/users/me`
- `GET /api/users/mentors` lists members who opted into mentoring.
- `GET /api/posts?type=...`, `GET /api/posts/mine`, `POST /api/posts`, `POST /api/posts/{id}/close`, `POST /api/posts/{id}/reopen`
- `POST /api/posts/{id}/requests`, `GET /api/posts/requests?direction=sent|received`, `POST /api/posts/requests/{id}/accept`, `POST /api/posts/requests/{id}/reject`, `POST /api/posts/requests/{id}/revive`, `DELETE /api/posts/requests/{id}`
- `GET/POST /api/posts/{id}/comments`
- `POST /api/posts/{id}/mentorship-offers`, creator-only `GET` of those offers, `POST /api/mentorship/offers/{id}/accept`
- `POST /api/surveys`, `GET /api/surveys/{id}`, `POST /api/surveys/{id}/responses`, `GET /api/surveys/{id}/results` (creator only)
- `GET /api/chats`, `GET/POST /api/chats/{id}/messages`, `POST /api/chats/{id}/close`
- `GET /api/notifications`, `POST /api/notifications/{id}/read`, `POST /api/notifications/read-all`

Every write checks authentication, ownership, role rules, input length, and state transitions on the server. Requests can be withdrawn, and post owners can close or reopen posts and revive declined or expired requests. A scheduled task expires open posts after their optional deadline and notifies affected users. The local browser demo is not an integrity boundary and must not be presented as production security.

## Implementation status

- Implemented in the frontend and API: Student/Teacher registration and login, editable profiles, mentor availability and directory, posts for all six modules, project/research join requests, comments, mentorship offers, surveys, showcase links/images, reactions, notifications, and accepted-request conversations.
- The MySQL schema and Docker Compose setup are prepared for a fresh database. The API does not auto-create or alter tables.
- Frontend and backend have passed a JavaScript syntax check and Maven compile. A live MySQL connection and end-to-end walkthrough have not been run in this environment.
- The first-version scope intentionally has no college verification. Accounts begin as `UNVERIFIED`.
- Survey authoring currently supports one question with either answer choices or free-text responses. Showcase media is supplied as a URL. The landing-page contact form is informational and is not connected to an API.

The next implementation milestone is the local database-backed walkthrough with one student account and one teacher account. Resolve any integration issues found there before calling the prototype ready for submission or production use.
