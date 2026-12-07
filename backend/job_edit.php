<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$requester = requireAuth(['staff_requester']);
$input = getInputData();

$requestId = validatePositiveInt($input['request_id'] ?? null, 'Request ID');
$documentTitle = trim((string) ($input['document_title'] ?? ''));
$pageCount = validatePositiveInt($input['page_count'] ?? null, 'Page count', 10000);
$copies = validatePositiveInt($input['copies'] ?? null, 'Number of copies', 5000);
$printMode = strtolower(trim((string) ($input['print_mode'] ?? '')));

if ($documentTitle === '' || mb_strlen($documentTitle) < 2 || mb_strlen($documentTitle) > 255) {
    jsonResponse(false, 'Document title must be between 2 and 255 characters.', null, 400);
}

if (!in_array($printMode, ['black_and_white', 'colour'], true)) {
    jsonResponse(false, 'Print mode must be black_and_white or colour.', null, 400);
}

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare('SELECT * FROM PRINT_REQUESTS WHERE request_id = ? LIMIT 1');
    $stmt->execute([$requestId]);
    $existing = $stmt->fetch();

    if (!$existing) {
        jsonResponse(false, 'Print request not found.', null, 404);
    }

    if ((int) $existing['requester_id'] !== $requester['user_id']) {
        jsonResponse(false, 'You can only edit your own print requests.', null, 403);
    }

    if (!empty($existing['deleted_at'])) {
        jsonResponse(false, 'Cancelled print requests cannot be edited.', null, 409);
    }

    if ($existing['status'] !== 'pending') {
        jsonResponse(false, 'Only pending print requests can be edited.', null, 409);
    }

    $newFilePath = $existing['file_path'];
    if (!empty($_FILES['pdf_file']) && ($_FILES['pdf_file']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
        validatePdfUpload($_FILES['pdf_file']);
        $newFilePath = saveUploadedPdf($_FILES['pdf_file'], $requester['user_id']);
    }

    $updateStmt = $pdo->prepare(
        'UPDATE PRINT_REQUESTS
         SET document_title = ?, page_count = ?, copies = ?, print_mode = ?, file_path = ?
         WHERE request_id = ? AND requester_id = ? AND status = \'pending\' AND deleted_at IS NULL'
    );
    $updateStmt->execute([
        $documentTitle,
        $pageCount,
        $copies,
        $printMode,
        $newFilePath,
        $requestId,
        $requester['user_id'],
    ]);

    $fetchStmt = $pdo->prepare(
        'SELECT p.*, u.full_name AS requester_name
         FROM PRINT_REQUESTS p
         INNER JOIN USERS u ON p.requester_id = u.user_id
         WHERE p.request_id = ? LIMIT 1'
    );
    $fetchStmt->execute([$requestId]);
    $updated = $fetchStmt->fetch();

    jsonResponse(true, 'Print request updated successfully.', [
        'job' => formatJobRow($updated),
    ]);
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while updating print request.', null, 500);
}
