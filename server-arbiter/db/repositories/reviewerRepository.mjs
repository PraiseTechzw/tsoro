import {
  assertCanManageRole,
  assertCanReviewSubmission,
  ROLES,
} from "../../auth/rbac.mjs";

/**
 * Human-led Cultural Reviewer management & submission review repository.
 *
 * ZERO fabricated reviewer identities. ZERO auto-approval.
 * Every role appointment and cultural verification decision is RBAC-gated
 * and written into the immutable audit_logs table in the same transaction.
 */

const DECISION_TO_SUBMISSION_STATUS = Object.freeze({
  START_REVIEW: "UNDER_REVIEW",
  REQUEST_CHANGES: "CHANGES_REQUESTED",
  APPROVE_DOCUMENTED: "APPROVED_DOCUMENTED",
  REJECT: "REJECTED",
});

export function createReviewerRepository(db, auditRepo) {
  /**
   * Lists currently appointed human cultural reviewers (empty until appointed).
   */
  async function listAppointedReviewers() {
    const result = await db.query(
      `SELECT u.id, p.username, p.display_name, ur.granted_by, ur.reason, ur.granted_at
       FROM user_roles ur
       JOIN users u ON u.id = ur.user_id
       LEFT JOIN profiles p ON p.user_id = u.id
       WHERE ur.role_code = $1 AND u.status = 'active'
       ORDER BY ur.granted_at ASC`,
      [ROLES.CULTURAL_REVIEWER]
    );
    return result.rows ?? [];
  }

  /**
   * Grants or revokes a role (including CULTURAL_REVIEWER). SUPER_ADMIN only.
   */
  async function grantRole({ actor, targetUserId, roleCode, reason }) {
    assertCanManageRole({ actor, targetUserId, roleCode, reason });

    return db.withTransaction(async (tx) => {
      await tx.query(
        `INSERT INTO user_roles (user_id, role_code, granted_by, reason)
         VALUES ($1, $2, $3, $4)
         ON CONFLICT (user_id, role_code) DO UPDATE
           SET granted_by = EXCLUDED.granted_by,
               reason = EXCLUDED.reason,
               granted_at = NOW()`,
        [targetUserId, roleCode, actor.userId, reason.trim()]
      );

      await auditRepo.record(
        {
          actorUserId: actor.userId,
          actorRole: ROLES.SUPER_ADMIN,
          action: "ROLE_GRANTED",
          entityType: "user_role",
          entityId: `${targetUserId}:${roleCode}`,
          metadata: { targetUserId, roleCode, reason: reason.trim() },
        },
        tx
      );

      return { targetUserId, roleCode, grantedBy: actor.userId };
    });
  }

  /**
   * Submits a new cultural record. ALWAYS defaults to SUBMITTED (never auto-approved).
   */
  async function createSubmission({
    submittedBy,
    existingGameId = null,
    proposedName,
    languageCode = null,
    regionText = null,
    rulesMarkdown,
    sourcesMarkdown = null,
  }) {
    if (!submittedBy || !proposedName?.trim() || !rulesMarkdown?.trim()) {
      throw new Error("submittedBy, proposedName, and rulesMarkdown are required.");
    }
    const result = await db.query(
      `INSERT INTO cultural_submissions (
         submitted_by, existing_game_id, proposed_name, language_code, region_text,
         rules_markdown, sources_markdown, status
       )
       VALUES ($1, $2, $3, $4, $5, $6, $7, 'SUBMITTED')
       RETURNING id, submitted_by, proposed_name, status, created_at`,
      [
        submittedBy,
        existingGameId,
        proposedName.trim(),
        languageCode,
        regionText,
        rulesMarkdown.trim(),
        sourcesMarkdown,
      ]
    );
    return result.rows?.[0] ?? null;
  }

  /**
   * Records a human reviewer decision on a submission with self-review prevention
   * and transactional audit logging.
   */
  async function reviewSubmission({ actor, submissionId, decision, notes }) {
    return db.withTransaction(async (tx) => {
      const subRes = await tx.query(
        `SELECT id, submitted_by, status FROM cultural_submissions WHERE id = $1 FOR UPDATE`,
        [submissionId]
      );
      const submission = subRes.rows?.[0];
      if (!submission) {
        throw new Error(`Submission '${submissionId}' not found.`);
      }

      assertCanReviewSubmission({
        actor,
        submissionOwnerUserId: submission.submitted_by,
        decision,
        notes,
      });

      const nextStatus = DECISION_TO_SUBMISSION_STATUS[decision];

      const reviewRes = await tx.query(
        `INSERT INTO submission_reviews (submission_id, reviewer_user_id, decision, notes)
         VALUES ($1, $2, $3, $4)
         RETURNING id, submission_id, reviewer_user_id, decision, notes, reviewed_at`,
        [submissionId, actor.userId, decision, notes.trim()]
      );

      await tx.query(
        `UPDATE cultural_submissions SET status = $2, updated_at = NOW() WHERE id = $1`,
        [submissionId, nextStatus]
      );

      await auditRepo.record(
        {
          actorUserId: actor.userId,
          actorRole: actor.roles?.includes(ROLES.CULTURAL_REVIEWER)
            ? ROLES.CULTURAL_REVIEWER
            : ROLES.SUPER_ADMIN,
          action: "SUBMISSION_REVIEWED",
          entityType: "cultural_submission",
          entityId: submissionId,
          metadata: { previousStatus: submission.status, nextStatus, decision },
        },
        tx
      );

      return {
        review: reviewRes.rows?.[0] ?? null,
        status: nextStatus,
      };
    });
  }

  return Object.freeze({
    listAppointedReviewers,
    grantRole,
    createSubmission,
    reviewSubmission,
  });
}
