SELECT document, NULL AS page, preset FROM notebook_paper
UNION ALL SELECT document, page, preset FROM paper
ORDER BY document, page;
