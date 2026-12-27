# eval-06 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

与信限度額を超える受注について、REQ-003は「登録できない」、REQ-004は「営業課長の承認を得れば登録できる」としている。REQ-003に承認時の例外を明記するか決める必要がある。あわせて、承認待ちの受注をどの状態で保持するかを決める必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時（当日中に作成）、REQ-024では15時（以降は翌営業日）となっている。正しい時刻を一つに決める必要がある。あわせて、締め時刻ちょうどの受注の扱いと、非営業日に登録した受注の扱いも定義する必要がある。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止を求めるが、REQ-027は毎日2時から4時の停止を前提としている。停止時間を許容して稼働時間を見直すか、無停止でバックアップする方式にするかを決める必要がある。計画停止や保守時間の扱いも決める必要がある。

## Finding 4

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-004, REQ-006

与信判定の「未回収額」と「受注金額」の定義がない。未回収額に未出荷の受注や未請求の出荷分を含むか、金額が税込か、値引後かを決める必要がある。また、受注変更で金額が増える場合や、承認後に内容を変更する場合に、再判定と再承認を行うかも決める必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019, REQ-024

請求書は「出荷した受注」を対象とするが、出荷実績を登録する機能がない。誰がいつ出荷を登録するか、分割出荷や欠品時の扱い、出荷指示の出力先を定義する必要がある。

## Finding 6

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017

在庫数を照会し、在庫で発注案を作るが、在庫を増減させる処理がない。入荷・出荷による更新、受注時の引当の有無、棚卸などの在庫調整、「現在の在庫数」の定義、在庫不足時の受注の可否を決める必要がある。

## Finding 7

- kind: MISSING
- severity: WARN
- requirements: REQ-004, REQ-023

営業課長の承認を行う機能の定義がない。申請、通知、承認、差戻し・却下、代理承認、承認履歴を決める必要がある。与信超過と値引きの両方に該当する場合の承認の扱いも決める必要がある。

## Finding 8

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態の種類と遷移が定義されていない。「登録」と「確定」の違い、承認待ち、出荷指示済、出荷済、請求済、取消などを定義する必要がある。承認前の受注が出荷指示や注文請書の対象になるかも決める必要がある。

## Finding 9

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-019

出荷指示後の変更・取消や返品が必要になった場合の扱いがない。禁止するのか、別の手続き（出荷停止、返品、赤伝など）を設けるのかを決め、請求への反映方法も定義する必要がある。

## Finding 10

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-006, REQ-022

受注で変更できるのは数量と希望納期だけと読める。商品、取引先、単価、値引率の誤りをどう直すか（変更を許可するか、取消して再登録するか）を決める必要がある。

## Finding 11

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-002

受注の入力条件が定義されていない。1受注に複数の明細を持てるか、必須項目、数量の範囲と小数の可否、希望納期の指定可能な日付、入力エラー時の扱いを決める必要がある。受注番号の形式と、取消した番号の再利用の可否も決める必要がある。

## Finding 12

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

取引先・仕入先・商品の各マスタで、必須項目、一意キー（取引先コード、商品コードなど）、桁数・形式、締め日の指定方法が未定である。取引実績のあるデータの削除や利用停止の扱いと、単価改定が既存受注に影響するかも決める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-022, REQ-023

値引率の下限・上限や小数桁が未定で、「自由に」では100%超や負の値も許されるように読める。入力範囲を決める必要がある。取引先別単価や手入力の単価を下げた場合を、10%の承認判定に含めるかも決める必要がある。

## Finding 14

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-016, REQ-021

取引先別単価が未設定の場合の初期表示（標準単価を使うか）、営業担当者が単価を上書きできるか、取引先別単価を誰が設定するかを確認する必要がある。適用期間の要否も確認する。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く納期を回答」は判定できず、回答の機能も不明である。回答の期限、納期の決め方（在庫、入荷予定日など）、回答内容の記録や出力方法を決める必要がある。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-009, REQ-024

出荷指示を自動で作るのか担当者が作るのか、担当者は誰かが未定である。希望納期が先の受注も当日に出荷指示するのか、承認待ちや在庫不足の受注をどう扱うかも決める必要がある。

## Finding 17

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-012, REQ-013

「在庫が少なくなった」の判定基準、発注点や発注数量の決め方、仕入先の選び方、作成のタイミングが未定である。発注残の考慮と、発注案を確認して発注登録にする手順も決める必要がある。

## Finding 18

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

REQ-029は発注の変更・取消の履歴を求めるが、発注を変更・取消する機能がない。実行できる人と条件（入荷前に限るかなど）を定義する必要がある。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

分割入荷、過剰入荷、不良品があった場合の扱いと発注の完了条件が未定である。差異の記録項目、記録者、記録後の処理（残数の管理、返品、在庫への反映）を決める必要がある。

## Finding 20

- kind: MISSING
- severity: ERROR
- requirements: REQ-003, REQ-011, REQ-019

消費税の扱いがどの要件にもない。税率（複数税率の有無）、端数処理、計算単位、注文請書・請求書の必須記載項目（適格請求書への対応など）を決める必要がある。与信判定の金額にも影響する。

## Finding 21

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-019

請求書の作成条件が不足している。自動か手動か、締め日が非営業日の場合、締め後に判明した訂正の扱い、再発行、二重請求の防止、出力形式を決める必要がある。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-020

入金データの登録方法（手入力か取込か）がない。一部入金、過入金、複数請求の一括入金、手数料差額、消込の取消の扱いと、未回収額への反映時点を決める必要がある。

## Finding 23

- kind: MISSING
- severity: INFO
- requirements: REQ-014, REQ-017

仕入先の支払条件を管理するが、仕入計上や支払の機能がない。対象外かどうかを確認する必要がある。

## Finding 24

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-010, REQ-011, REQ-015, REQ-016, REQ-019, REQ-028

役割と操作権限の対応が定義されていない。商品管理、一覧検索、請求書作成などは実行者の記載がない。また、営業担当者が自分で与信限度額を変更できると与信管理が働かないおそれがある。権限表を作り、閲覧範囲も決める必要がある。

## Finding 25

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の認証と管理の要件がない。ログイン方法、パスワードなどの認証方式、利用者と役割の登録・停止、通信やデータの保護を決める必要がある。

## Finding 26

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

性能の基準がない。「快適な速度」を、対象の画面や処理ごとの応答時間として数値で定める必要がある。前提となる利用者数、同時利用数、データ件数も決める必要がある。

## Finding 27

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

障害時の復旧と運用の要件がない。バックアップの保管世代・保管場所、復旧目標時間と復旧時点、可用性の目標、障害の監視と通知を決める必要がある。

## Finding 28

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間が「一定期間」で未定である。記録項目（操作者、日時、変更前後の値）と閲覧できる人も決める必要がある。承認、与信限度額・単価の変更、入金消込を対象にするかも確認する。

## Finding 29

- kind: MISSING
- severity: ERROR
- requirements: REQ-030, REQ-003, REQ-005

移行対象が受注と取引先だけで、商品、仕入先、在庫数、発注残、未回収の請求、取引先別単価が含まれていない。これらがないと与信判定や在庫照会ができない。対象、期間、移行方法、件数の照合方法を決める必要がある。

## Finding 30

- kind: MISSING
- severity: INFO
- requirements: REQ-003, REQ-006, REQ-007

複数の利用者が同じ受注や在庫を同時に操作した場合や、同じ取引先の受注を同時に登録して与信限度額を超える場合の扱いがない。排他制御の方針を確認する必要がある。
