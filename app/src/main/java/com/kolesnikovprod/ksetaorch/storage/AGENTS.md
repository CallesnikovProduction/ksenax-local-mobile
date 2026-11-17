# AGENTS.md — OpenKsenax Storage

## Scope

This file applies to the `storage` package and its subpackages.

## Working principles

- Treat the current source code as the source of truth for implemented behavior.
- Do not assume that existing documentation accurately reflects the implementation.
- Do not introduce architectural changes, refactoring, or new abstractions without a task-specific justification.
- Inspect relevant callers and dependencies before modifying a public contract.
- Preserve existing user data and storage compatibility unless explicitly instructed otherwise.
- Do not claim that functionality is implemented or verified without supporting evidence.

## Architecture

Architecture-specific rules will be added incrementally after reviewing the corresponding source code.

Do not infer implementation details from package names, previous documentation, or planned architecture.

## Chat storage — Room repository

- `RoomOKxChatRepository` implements `OKxChatRepository` using `KsenaxChatDatabase` and its DAO.
- Expose domain models through the repository contract; do not leak Room entities to consumers.
- Keep multi-step persistence operations inside Room transactions.
- `saveChat()` currently replaces the entire message history; inspect its callers before changing this behavior.
- `appendMessage()` calculates the next message position, inserts the message, and updates chat metadata within one transaction.
- Keep entity/domain mapping separate from UI mapping.
- Prefer extracting cohesive mapping functions over adding unnecessary mapper interfaces or services.

## Chat storage — DAO

- `OKxChatDao` is the Room DAO for chat and message tables.
- Keep SQL queries and direct entity operations in the DAO; coordinate multi-step persistence workflows in `RoomOKxChatRepository`.
- Relation queries use `@Transaction` for consistent chat/message reads.
- `nextMessagePosition()` returns `COALESCE(MAX(position), -1) + 1` for a given chat.
- Do not invoke `deleteMessages()` as an independent history-replacement workflow; keep it inside a transaction with the corresponding inserts.
- Before changing chat ordering, timestamps, or message positions, inspect repository behavior and database constraints.

**## Chat repository contract

- `OKxChatRepository` is the storage-facing domain contract for chat persistence.
- Consumers depend on the repository interface, not on Room DAO, database, or entities.
- Keep Room-specific mapping and transaction details in `RoomOKxChatRepository`.
- Preserve the distinction between reactive reads (`Flow`) and suspending write operations.
- Define missing-record and failure semantics explicitly before changing the public API.**

## Chat domain models

- `OKxStoredChat` and `OKxStoredMessage` are persistence-domain models; keep them independent of Room entities and presentation state.
- `0L` denotes an unsaved chat/message ID.
- Message order is defined by `OKxStoredChat.messages`; `saveChat()` maps list indices to database positions.
- `workspaceDisplayPath` is display-only; never use it to access files.
- Enum names are persisted as SQLite strings. Renaming `OKxStoredChatMode` or `OKxMessageRole` values requires a data migration.
- Preserve existing serialized values and defaults unless the storage contract is intentionally migrated.

## Chat persistence entities

- `OKxChatEntity` maps to `chats`; `OKxMessageEntity` maps to `chat_messages`.
- `chat_messages.chat_id` references `chats.id` with `ON DELETE CASCADE`.
- `(chat_id, position)` is unique; message ordering is maintained by the repository.
- Keep SQLite table and column names stable during Kotlin class renames.
- Any entity or index change requires reviewing the Room schema version, migrations, and exported schema files.
- Do not introduce destructive migrations for persisted chat history without explicit approval.

## Chat relation model

- `OKxChatWithMessages` is a Room read model, not a database entity.
- `@Embedded` maps chat columns; `@Relation` loads messages using `chats.id = chat_messages.chat_id`.
- Relation results do not guarantee message ordering; sort by `position` when mapping to domain.
- Use transactional reads for queries that assemble chat/message relations.
- Before changing `observeChats()`, check whether consumers need full message histories or only chat metadata.