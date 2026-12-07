<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$operator = requireAuth(['print_operator']);
$input = getInputData();

$requestId = validatePositiveInt($input['request_id'] ?? null, 'Request ID');
$newStatus = strtolower(trim((string) ($input['new_status'] ?? '')));

if (!in_array($newStatus, ['in_progress', 'ready'], true)) {
    jsonResponse(false, 'Target status must be in_progress or ready.', null, 400);
}

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare('SELECT * FROM PRINT_REQUESTS WHERE request_id = ? LIMIT 1');
    $stmt->execute([$requestId]);
    $existing = $stmt->fetch();

    if (!$existing) {
        jsonResponse(false, 'Print request not found.', null, 404);
    }

    if (!empty($existing['deleted_at'])) {
        jsonResponse(false, 'Cannot update status of a cancelled print request.', null, 409);
    }

    $allowedTransitions = [
        'pending'     => 'in_progress',
        'in_progress' => 'ready',
    ];

    $currentStatus = $existing['status'];
    if (($allowedTransitions[$currentStatus] ?? null) !== $newStatus) {
        jsonResponse(
            false,
            "Invalid status transition from '{$currentStatus}' to '{$newStatus}'. Jobs must move Pending -> In Progress -> Ready in order.",
            null,
            409
        );
    }

    $updateStmt = $pdo->prepare(
        'UPDATE PRINT_REQUESTS SET status = ? WHERE request_id = ? AND status = ? AND deleted_at IS NULL'
    );
    $updateStmt->execute([$newStatus, $requestId, $currentStatus]);

    $fetchStmt = $pdo->prepare(
        'SELECT p.*, u.full_name AS requester_name
         FROM PRINT_REQUESTS p
         INNER JOIN USERS u ON p.requester_id = u.user_id
         WHERE p.request_id = ? LIMIT 1'
    );
    $fetchStmt->execute([$requestId]);
    $updated = $fetchStmt->fetch();

    $label = $newStatus === 'in_progress' ? 'In Progress' : 'Ready';
    jsonResponse(true, "Job #{$requestId} marked as {$label} by {$operator['full_name']}.", [
        'job' => formatJobRow($updated),
    ]);
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while updating job status.', null, 500);
}
