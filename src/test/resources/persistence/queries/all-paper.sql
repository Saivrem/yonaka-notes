SELECT json_array('import', sha256, document) FROM imports
UNION ALL SELECT json_array('notebook', document, preset) FROM notebook_paper
UNION ALL SELECT json_array('page', document, page, preset) FROM paper
ORDER BY 1;
