<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$requester = requireAuth(['staff_requester']);

$documentTitle = trim((string) ($_POST['document_title'] ?? ''));
$pageCount = validatePositiveInt($_POST['page_count'] ?? null, 'Page count', 10000);
$copies = validatePositiveInt($_POST['copies'] ?? null, 'Number of copies', 5000);
$printMode = strtolower(trim((string) ($_POST['print_mode'] ?? '')));

if ($documentTitle === '' || mb_strlen($documentTitle) < 2 || mb_strlen($documentTitle) > 255) {
    jsonResponse(false, 'Document title must be between 2 and 255 characters.', null, 400);
}

if (!in_array($printMode, ['black_and_white', 'colour'], true)) {
    jsonResponse(false, 'Print mode must be black_and_white or colour.', null, 400);
}

if (empty($_FILES['pdf_file'])) {
    jsonResponse(false, 'A PDF document upload (pdf_file) is required.', null, 400);
}

validatePdfUpload($_FILES['pdf_file']);
$filePath = saveUploadedPdf($_FILES['pdf_file'], $requester['user_id']);

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare(
        "INSERT INTO PRINT_REQUESTS
            (requester_id, document_title, page_count, copies, print_mode, file_path, status, created_at, deleted_at)
         VALUES (?, ?, ?, ?, ?, ?, 'pending', NOW(), NULL)"
    );
    $stmt->execute([
        $requester['user_id'],
        $documentTitle,
        $pageCount,
        $copies,
        $printMode,
        $filePath,
    ]);

    $requestId = (int) $pdo->lastInsertId();

    $fetchStmt = $pdo->prepare(
        'SELECT p.*, u.full_name AS requester_name
         FROM PRINT_REQUESTS p
         INNER JOIN USERS u ON p.requester_id = u.user_id
         WHERE p.request_id = ? LIMIT 1'
    );
    $fetchStmt->execute([$requestId]);
    $job = $fetchStmt->fetch();

    jsonResponse(true, 'Print request submitted successfully.', [
        'job' => formatJobRow($job),
    ], 201);
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while saving print request.', null, 500);
}
