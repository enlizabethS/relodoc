-- Demonstration workspaces, maintained by the application, not legal requirements.
INSERT INTO requirement_templates
(id, country_code, title, description, published, created_at, updated_at, version)
VALUES
('10000000-0000-4000-8000-000000000001', 'ES', 'Spain: personal relocation plan',
 'Example document workspace. An expert can adapt these personal planning steps to your situation.', true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('10000000-0000-4000-8000-000000000002', 'AT', 'Austria: personal relocation plan',
 'Example document workspace for organizing a move and reviewing document copies.', true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0);
INSERT INTO template_items
(id, template_id, title, instructions, position, required, document_required, expiry_required, created_at, updated_at, version)
VALUES
('20000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','Passport copy','Upload a readable copy and enter the expiry date.',1,true,true,true,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0),
('20000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','Supporting documents','Collect the supporting documents agreed with your expert.',2,true,true,false,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0),
('20000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000001','Confirm personal travel plan','Review your planned dates and mark this step complete.',3,true,false,false,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0),
('20000000-0000-4000-8000-000000000004','10000000-0000-4000-8000-000000000002','Passport copy','Upload a readable copy and enter the expiry date.',1,true,true,true,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0),
('20000000-0000-4000-8000-000000000005','10000000-0000-4000-8000-000000000002','Supporting documents','Collect the supporting documents agreed with your expert.',2,true,true,false,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0),
('20000000-0000-4000-8000-000000000006','10000000-0000-4000-8000-000000000002','Confirm personal travel plan','Review your planned dates and mark this step complete.',3,true,false,false,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0);
