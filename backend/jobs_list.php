<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('GET');

$user = requireAuth(['staff_requester', 'print_operator']);
$view = strtolower(trim((string) ($_GET['view'] ?? 'active')));
$statusFilter = strtolower(trim((string) ($_GET['status'] ?? '')));

if (!in_array($view, ['active', 'cancelled'], true)) {
    jsonResponse(false, 'Invalid view parameter. Expected active or cancelled.', null, 400);
}

if ($view === 'cancelled' && $user['role'] !== 'print_operator') {
    jsonResponse(false, 'Only print operators can view cancelled job history.', null, 403);
}

if ($statusFilter !== '' && !in_array($statusFilter, ['pending', 'in_progress', 'ready'], true)) {
    jsonResponse(false, 'Invalid status filter.', null, 400);
}

try {
    $pdo = getDbConnection();

    $where = [];
    $params = [];

    if ($user['role'] === 'staff_requester') {
        $where[] = 'p.requester_id = ?';
        $params[] = $user['user_id'];
    }

    if ($view === 'cancelled') {
        $where[] = 'p.deleted_at IS NOT NULL';
    } else {
        $where[] = 'p.deleted_at IS NULL';
        if ($statusFilter !== '') {
            $where[] = 'p.status = ?';
            $params[] = $statusFilter;
        }
    }

    $orderBy = $view === 'cancelled'
        ? 'p.deleted_at DESC, p.request_id DESC'
        : 'p.created_at DESC, p.request_id DESC';

    $sql = 'SELECT p.request_id, p.requester_id, u.full_name AS requester_name,
                   p.document_title, p.page_count, p.copies, p.print_mode,
                   p.file_path, p.status, p.created_at, p.deleted_at
            FROM PRINT_REQUESTS p
            INNER JOIN USERS u ON p.requester_id = u.user_id
            WHERE ' . implode(' AND ', $where) . '
            ORDER BY ' . $orderBy . '
            LIMIT 200';

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);
    $rows = $stmt->fetchAll();

    $jobs = array_map('formatJobRow', $rows);

    if ($view === 'active' && $statusFilter === '') {
        $pendingCount = 0;
        $inProgressCount = 0;
        $readyCount = 0;
        foreach ($rows as $r) {
            if ($r['status'] === 'pending') {
                $pendingCount++;
            } elseif ($r['status'] === 'in_progress') {
                $inProgressCount++;
            } elseif ($r['status'] === 'ready') {
                $readyCount++;
            }
        }
        $cancelledCount = 0;
        if ($user['role'] === 'print_operator') {
            $cntStmt = $pdo->query('SELECT COUNT(*) FROM PRINT_REQUESTS WHERE deleted_at IS NOT NULL');
            $cancelledCount = (int) $cntStmt->fetchColumn();
        }
    } else {
        if ($user['role'] === 'staff_requester') {
            $sumStmt = $pdo->prepare(
                "SELECT
                    SUM(CASE WHEN deleted_at IS NULL AND status = 'pending' THEN 1 ELSE 0 END) AS pending_count,
                    SUM(CASE WHEN deleted_at IS NULL AND status = 'in_progress' THEN 1 ELSE 0 END) AS in_progress_count,
                    SUM(CASE WHEN deleted_at IS NULL AND status = 'ready' THEN 1 ELSE 0 END) AS ready_count,
                    0 AS cancelled_count
                 FROM PRINT_REQUESTS
                 WHERE requester_id = ?"
            );
            $sumStmt->execute([$user['user_id']]);
        } else {
            $sumStmt = $pdo->query(
                "SELECT
                    SUM(CASE WHEN deleted_at IS NULL AND status = 'pending' THEN 1 ELSE 0 END) AS pending_count,
                    SUM(CASE WHEN deleted_at IS NULL AND status = 'in_progress' THEN 1 ELSE 0 END) AS in_progress_count,
                    SUM(CASE WHEN deleted_at IS NULL AND status = 'ready' THEN 1 ELSE 0 END) AS ready_count,
                    SUM(CASE WHEN deleted_at IS NOT NULL THEN 1 ELSE 0 END) AS cancelled_count
                 FROM PRINT_REQUESTS"
            );
        }

        $sumRow = $sumStmt->fetch() ?: [];
        $pendingCount = (int) ($sumRow['pending_count'] ?? 0);
        $inProgressCount = (int) ($sumRow['in_progress_count'] ?? 0);
        $readyCount = (int) ($sumRow['ready_count'] ?? 0);
        $cancelledCount = (int) ($sumRow['cancelled_count'] ?? 0);
    }

    jsonResponse(true, 'Print requests retrieved successfully.', [
        'view'    => $view,
        'jobs'    => $jobs,
        'summary' => [
            'pending'     => $pendingCount,
            'in_progress' => $inProgressCount,
            'ready'       => $readyCount,
            'cancelled'   => $cancelledCount,
            'total_active' => $pendingCount + $inProgressCount + $readyCount,
        ],
    ]);
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while fetching print requests.', null, 500);
}
